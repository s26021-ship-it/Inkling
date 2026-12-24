package com.project.inkling.ui.capture

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 화면을 벗어나는 두 가지 방법. */
enum class UnderlineExit { BACK, RETAKE }

class UnderlineViewModel(
    private val savedStateHandle: SavedStateHandle,
    pageStore: RecognizedPageStore,
    bookRepository: BookRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {
    // 앱이 꺼졌다 켜지면 저장소가 비므로 읽은 쪽을 함께 저장한다.
    private val savedPage = savedStateHandle.getStateFlow<ArrayList<String>?>(KEY_PAGE, null)

    // 되돌리기 이력과 함께 저장한다. 첫 항목은 빈 상태이고 마지막이 지금 상태다.
    private val history =
        savedStateHandle.getStateFlow(KEY_HISTORY, arrayListOf(HighlightBoard().toArray()))
    private val tool = savedStateHandle.getStateFlow(KEY_TOOL, UnderlineTool.PEN.name)
    private val pendingExit = savedStateHandle.getStateFlow<String?>(KEY_EXIT, null)
    private var selectedBookId: String? = null

    val uiState: StateFlow<UnderlineUiState>

    init {
        // 화면이 살아 있는 채로 다시 찍을 수 있어 새 쪽이 올 때마다 받는다.
        viewModelScope.launch {
            pageStore.latest.filterNotNull().collect(::adopt)
        }
        uiState = combine(
            savedPage.map { it?.toBookPage() },
            history,
            tool,
            pendingExit,
            observeSelectedBook(
                bookRepository,
                settingsRepository,
                savedStateHandle.getStateFlow<String?>(KEY_BOOK, null),
            ),
        ) { recognized, boards, toolName, exit, book ->
            selectedBookId = book?.id
            UnderlineUiState(
                page = recognized,
                board = boards.last().toBoard().within(recognized?.text),
                tool = UnderlineTool.valueOf(toolName),
                canUndo = recognized != null && boards.size > 1,
                isLeaveDialogVisible = exit != null,
                isPageMissing = recognized == null,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = UnderlineUiState(page = page),
        )
    }

    private val board: HighlightBoard
        get() = history.value.last().toBoard().within(pageText)

    private val page: BookPage?
        get() = savedPage.value?.toBookPage()

    private val pageText: String?
        get() = page?.text

    // 다른 쪽이면 앞서 칠한 곳과 확인 창을 버린다.
    private fun adopt(recognized: RecognizedPage) {
        if (savedPage.value?.first() == recognized.id) return
        savedStateHandle[KEY_PAGE] = recognized.toStrings()
        savedStateHandle[KEY_HISTORY] = arrayListOf(HighlightBoard().toArray())
        savedStateHandle[KEY_EXIT] = null
    }

    // 책 선택 시트에서 고른 책. null이면 앞서 고른 것을 그대로 둔다.
    fun onBookChosen(bookId: String?) {
        if (bookId != null) savedStateHandle[KEY_BOOK] = bookId
    }

    fun onToolSelected(selectedTool: UnderlineTool) {
        savedStateHandle[KEY_TOOL] = selectedTool.name
    }

    // 글을 한 번 누른다. 형광펜은 그 문장을 칠하고, 지우개는 그 칠 전체를 지운다.
    fun onTextTapped(offset: Int) {
        val text = pageText ?: return
        if (tool.value == UnderlineTool.PEN.name) {
            sentenceAt(text, offset)?.let { span -> commit(board.paint(span)) }
        } else {
            board.at(offset)?.let { highlight -> commit(board.remove(highlight.id)) }
        }
    }

    // 문지르기를 끝낸다. 지나간 글자만 칠하거나 지운다.
    fun onTextDragged(span: TextSpan) {
        val text = pageText ?: return
        val trimmed = trimmedSpan(text, span.start, span.end) ?: return
        commit(
            if (tool.value == UnderlineTool.PEN.name) {
                board.paint(trimmed)
            } else {
                board.erase(trimmed, text)
            },
        )
    }

    // 선택 손잡이를 끌어 놓는다. 도구와 상관없이 그 칠의 범위를 바꾼다.
    fun onHandleDragged(id: Int, span: TextSpan) {
        val text = pageText ?: return
        val trimmed = trimmedSpan(text, span.start, span.end) ?: return
        commit(board.resize(id, trimmed))
    }

    // 화면 읽기에서 문장 하나를 담거나 뺀다. 도구와 상관없다.
    fun onSentenceToggled(span: TextSpan) {
        val painted = board.highlights.filter { it.span.overlaps(span) }
        commit(
            if (painted.isEmpty()) {
                board.paint(span)
            } else {
                painted.fold(board) { current, highlight -> current.remove(highlight.id) }
            },
        )
    }

    // 담은 문장을 골라 진하게 보인다. 칠이 바뀌지 않아 되돌리기 이력은 늘리지 않는다.
    fun onQuoteClick(id: Int) {
        val selected = board.select(id)
        if (selected == board) return
        savedStateHandle[KEY_HISTORY] = ArrayList(history.value.dropLast(1)).apply {
            add(selected.toArray())
        }
    }

    fun onQuoteRemoved(id: Int) = commit(board.remove(id))

    fun onUndo() {
        if (history.value.size > 1) {
            savedStateHandle[KEY_HISTORY] = ArrayList(history.value.dropLast(1))
        }
    }

    // 뒤로 가기나 다시 찍기를 누른다. 바로 나가도 되면 true이고, 칠한 곳이 있으면 확인 창을 띄운다.
    fun onExitRequested(exit: UnderlineExit): Boolean {
        if (board.highlights.isEmpty()) return true
        savedStateHandle[KEY_EXIT] = exit.name
        return false
    }

    fun onLeaveDismissed() {
        savedStateHandle[KEY_EXIT] = null
    }

    // 나가기를 확인한다. 처음에 누른 방법을 돌려준다.
    fun onLeaveConfirmed(): UnderlineExit? {
        val exit = pendingExit.value?.let(UnderlineExit::valueOf)
        savedStateHandle[KEY_EXIT] = null
        return exit
    }

    // 저장할 문장(담은 순서)과 고른 책, 인식한 쪽수. 모르는 것은 null이다.
    fun pickedSelection(): PickedSelection {
        val text = pageText.orEmpty()
        return PickedSelection(
            quotes = board.highlights.map { quoteText(text, it.span) },
            bookId = selectedBookId,
            pageNumber = page?.pageNumber,
        )
    }

    private fun commit(changed: HighlightBoard) {
        if (changed.highlights == board.highlights) {
            // 칠이 그대로면 고른 칠만 바뀐 것이다.
            changed.latestId?.let(::onQuoteClick)
            return
        }
        val boards = history.value + changed.toArray()
        savedStateHandle[KEY_HISTORY] = ArrayList(boards.takeLast(MAX_UNDO_STEPS + 1))
    }

    private companion object {
        const val KEY_HISTORY = "history"
        const val KEY_TOOL = "tool"
        const val KEY_EXIT = "exit"
        const val KEY_BOOK = "bookId"
        const val KEY_PAGE = "page"
        const val MAX_UNDO_STEPS = 50
    }
}

data class PickedSelection(
    val quotes: List<String>,
    val bookId: String?,
    val pageNumber: Int?,
)

// Bundle에 담을 수 있도록 [id, 쪽수, 이음 방법, 줄 글, …]로 바꾼다. 모르는 쪽수는 빈 글이다.
private fun RecognizedPage.toStrings(): ArrayList<String> = ArrayList<String>().also { values ->
    values.add(id)
    values.add(page.pageNumber?.toString().orEmpty())
    page.lines.forEach { line ->
        values.add(line.joiner.name)
        values.add(line.text)
    }
}

private fun List<String>.toBookPage(): BookPage = BookPage(
    lines = drop(2).chunked(2) { (joiner, text) -> PageLine(text, LineJoiner.valueOf(joiner)) },
    pageNumber = this[1].toIntOrNull(),
)

// Bundle에 담을 수 있도록 [가장 최근 id, id, 시작, 끝, …]로 바꾼다. 고른 칠이 없으면 0이다.
private fun HighlightBoard.toArray(): IntArray = IntArray(1 + highlights.size * 3).also { values ->
    values[0] = latestId ?: 0
    highlights.forEachIndexed { index, highlight ->
        values[1 + index * 3] = highlight.id
        values[2 + index * 3] = highlight.span.start
        values[3 + index * 3] = highlight.span.end
    }
}

private fun IntArray.toBoard(): HighlightBoard = HighlightBoard(
    highlights = (1 until size step 3).map { index ->
        Highlight(this[index], TextSpan(this[index + 1], this[index + 2]))
    },
    latestId = this[0].takeIf { it != 0 },
)
