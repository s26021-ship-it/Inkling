package com.project.inkling.ui.bookshelf.detail

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.project.inkling.data.cover.BookCoverImage
import com.project.inkling.data.cover.coverImage
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.UpdateResult
import com.project.inkling.data.repository.blankToNull
import com.project.inkling.domain.Book
import com.project.inkling.domain.BookInfo
import com.project.inkling.domain.BookSource
import com.project.inkling.domain.CoverColor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 책 정보 고치기의 입력 칸. */
class EditBookFields(
    val title: TextFieldState,
    val author: TextFieldState,
    val publisher: TextFieldState,
    val publishYear: TextFieldState,
    val pageCount: TextFieldState,
)

enum class EditBookDialog { EXIT_CONFIRM, COLOR_PICKER }

sealed interface EditBookUiState {
    data object Loading : EditBookUiState

    data class Content(
        val source: BookSource,
        val fields: EditBookFields,
        /** 지금 보여 줄 표지 색. 색을 고른 적이 없으면 null이다. */
        val coverColor: CoverColor?,
        val canSave: Boolean,
        val hasChanges: Boolean,
        val isSaving: Boolean,
        val dialog: EditBookDialog?,
        val coverImage: BookCoverImage? = null,
        /** 검색에서 받은 표지가 있는 책인지. */
        val hasLibraryCover: Boolean = false,
    ) : EditBookUiState

    /** 화면을 닫는다. [isHandled]면 이미 닫았다. */
    data class Closed(val isHandled: Boolean) : EditBookUiState
}

class EditBookViewModel(
    private val bookId: String,
    private val savedStateHandle: SavedStateHandle,
    private val bookRepository: BookRepository,
) : ViewModel() {
    private val fields = EditBookFields(
        title = restoredField(KEY_TITLE),
        author = restoredField(KEY_AUTHOR),
        publisher = restoredField(KEY_PUBLISHER),
        publishYear = restoredField(KEY_YEAR),
        pageCount = restoredField(KEY_PAGES),
    )
    private val mutableUiState = MutableStateFlow<EditBookUiState>(EditBookUiState.Loading)
    val uiState: StateFlow<EditBookUiState> = mutableUiState.asStateFlow()

    private var original: Book? = null

    init {
        if (savedStateHandle.get<Boolean>(KEY_EXIT_HANDLED) == true) {
            mutableUiState.value = EditBookUiState.Closed(isHandled = true)
        } else {
            viewModelScope.launch { load() }
        }
    }

    // 직접 등록한 책의 표지 색을 고른다.
    fun onColorSelected(color: CoverColor) {
        if (content?.source != BookSource.MANUAL) return
        savedStateHandle[KEY_COLOR] = color.rgb
        updateContent { it.copy(coverColor = color) }
    }

    // 색 직접 고르기 시트를 연다.
    fun onCustomColorClick() {
        showDialog(EditBookDialog.COLOR_PICKER)
    }

    // 창을 닫는다.
    fun onDialogDismissed() {
        showDialog(null)
    }

    // 뒤로. 고친 것이 있으면 먼저 묻는다.
    fun onCloseRequest() {
        // 불러오는 중이면 바로 닫는다. 이미 닫은 뒤의 요청은 close가 무시한다.
        val content = content
        when {
            content == null -> close()
            content.isSaving -> Unit
            hasChanges(content) -> showDialog(EditBookDialog.EXIT_CONFIRM)
            else -> close()
        }
    }

    // 고친 내용을 버리고 나간다.
    fun onExitConfirmed() {
        close()
    }

    // 책 정보를 저장한다. 연달아 눌러도 한 번만 저장한다.
    fun onSaveClick() {
        val content = content ?: return
        if (content.isSaving || !canSave(content.source)) return
        val info = draftInfo(content)
        updateContent { it.copy(isSaving = true) }
        viewModelScope.launch {
            when (bookRepository.updateBookInfo(bookId, info)) {
                UpdateResult.Updated, UpdateResult.NotFound -> close()
            }
        }
    }

    // 화면이 닫혔다. 다시 닫지 않는다.
    fun onClosed() {
        savedStateHandle[KEY_EXIT_HANDLED] = true
        mutableUiState.value = EditBookUiState.Closed(isHandled = true)
    }

    private suspend fun load() {
        val book = bookRepository.getBook(bookId)
        if (book == null) {
            close()
            return
        }
        // 불러오는 동안 닫았으면 화면을 되살리지 않는다.
        if (mutableUiState.value !is EditBookUiState.Loading) return
        original = book
        if (savedStateHandle.get<Boolean>(KEY_INITIALIZED) != true) {
            initialize(fields.title, KEY_TITLE, book.title)
            initialize(fields.author, KEY_AUTHOR, book.author)
            initialize(fields.publisher, KEY_PUBLISHER, book.publisher.orEmpty())
            initialize(fields.publishYear, KEY_YEAR, book.publishYear?.toString().orEmpty())
            initialize(fields.pageCount, KEY_PAGES, book.pageCount?.toString().orEmpty())
            savedStateHandle[KEY_INITIALIZED] = true
        }
        val content = EditBookUiState.Content(
            source = book.source,
            fields = fields,
            coverColor = savedStateHandle.get<Int>(KEY_COLOR)?.let(::CoverColor) ?: book.coverColor,
            coverImage = book.coverImage,
            hasLibraryCover = book.coverUrl != null,
            canSave = false,
            hasChanges = false,
            isSaving = false,
            dialog = savedStateHandle.get<String>(KEY_DIALOG)?.let(EditBookDialog::valueOf),
        )
        mutableUiState.value = content.withDerivedState()
        combine(
            persisted(fields.title, KEY_TITLE),
            persisted(fields.author, KEY_AUTHOR),
            persisted(fields.publisher, KEY_PUBLISHER),
            persisted(fields.publishYear, KEY_YEAR),
            persisted(fields.pageCount, KEY_PAGES),
        ) { values -> values.toList() }.collect { updateContent { it } }
    }

    private fun persisted(field: TextFieldState, key: String) =
        flow {
            snapshotFlow { field.text.toString() }.collect { text ->
                savedStateHandle[key] = text
                emit(text)
            }
        }

    private fun restoredField(key: String) = TextFieldState(savedStateHandle[key] ?: "")

    private fun initialize(field: TextFieldState, key: String, value: String) {
        savedStateHandle[key] = value
        field.edit { replace(0, length, value) }
    }

    private val content: EditBookUiState.Content?
        get() = mutableUiState.value as? EditBookUiState.Content

    private fun updateContent(change: (EditBookUiState.Content) -> EditBookUiState.Content) {
        mutableUiState.update { state ->
            if (state is EditBookUiState.Content) change(state).withDerivedState() else state
        }
    }

    private fun EditBookUiState.Content.withDerivedState() = copy(
        canSave = canSave(source),
        hasChanges = hasChanges(this),
    )

    // 제목은 꼭 있어야 하고, 직접 등록한 책은 저자도 있어야 한다.
    private fun canSave(source: BookSource): Boolean =
        fields.title.text.isNotBlank() &&
            (source != BookSource.MANUAL || fields.author.text.isNotBlank())

    // 저장할 값. 색은 바꿨을 때만 넘긴다. 기본 색을 넣으면 받아 온 표지가 지워진다.
    private fun draftInfo(content: EditBookUiState.Content) = BookInfo(
        title = fields.title.trimmed(),
        author = fields.author.trimmed(),
        publisher = fields.publisher.trimmed().blankToNull(),
        publishYear = fields.publishYear.positiveNumber(),
        pageCount = fields.pageCount.positiveNumber(),
        coverColor = content.coverColor.takeIf { it != original?.coverColor },
    )

    private fun hasChanges(content: EditBookUiState.Content): Boolean {
        val book = original ?: return false
        val originalInfo = BookInfo(
            title = book.title.trim(),
            author = book.author.trim(),
            publisher = book.publisher?.trim().blankToNull(),
            publishYear = book.publishYear?.takeIf { it > 0 },
            pageCount = book.pageCount?.takeIf { it > 0 },
            coverColor = null,
        )
        return draftInfo(content) != originalInfo
    }

    private fun TextFieldState.trimmed() = text.toString().trim()

    private fun TextFieldState.positiveNumber() = trimmed().toIntOrNull()?.takeIf { it > 0 }

    private fun showDialog(dialog: EditBookDialog?) {
        savedStateHandle[KEY_DIALOG] = dialog?.name
        updateContent { it.copy(dialog = dialog) }
    }

    private fun close() {
        if (mutableUiState.value is EditBookUiState.Closed) return
        mutableUiState.value = EditBookUiState.Closed(isHandled = false)
    }

    private companion object {
        const val KEY_INITIALIZED = "initialized"
        const val KEY_TITLE = "title"
        const val KEY_AUTHOR = "author"
        const val KEY_PUBLISHER = "publisher"
        const val KEY_YEAR = "publishYear"
        const val KEY_PAGES = "pageCount"
        const val KEY_COLOR = "coverColor"
        const val KEY_DIALOG = "dialog"
        const val KEY_EXIT_HANDLED = "exitHandled"
    }
}
