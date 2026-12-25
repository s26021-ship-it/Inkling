package com.project.inkling.ui.navigation

import androidx.compose.runtime.MutableState
import kotlinx.serialization.Serializable

enum class AppTab { HOME, BOOKS }

/** 다른 화면이 닫히며 [AppKey.id] 화면에 남긴 결과. 받은 화면이 처리한 뒤 비운다. */
@Serializable
data class EntryResult(
    val pickedBookId: String? = null,
    val deletedQuoteId: String? = null,
    val deletionId: Long? = null,
    val isEdited: Boolean = false,
)

/**
 * 홈과 책장 두 뒤로 가기 목록을 바꾼다. 각 목록의 첫 화면은 지우지 않는다.
 *
 * 이동은 부른 화면이 맨 위일 때만 해서 연달아 눌러도 한 번만 일어난다.
 */
class AppNavigator(
    private val home: MutableList<AppKey>,
    private val books: MutableList<AppKey>,
    private val tabState: MutableState<AppTab>,
    private val results: MutableState<Map<String, EntryResult>>,
) {
    val tab: AppTab get() = tabState.value

    private val current: MutableList<AppKey>
        get() = if (tab == AppTab.HOME) home else books

    val top: AppKey get() = current.last()

    fun result(key: AppKey): EntryResult = results.value[key.id] ?: EntryResult()

    fun push(from: AppKey, to: AppKey) {
        if (top == from) current.add(to)
    }

    fun pushOnTop(to: AppKey) {
        val shown = top
        val isSameQuote = shown is AppKey.QuoteDetail && to is AppKey.QuoteDetail &&
            shown.quoteId == to.quoteId
        if (!isSameQuote) current.add(to)
    }

    /** 화면이 스스로 닫힌다. 이미 닫혔으면 아무 일도 없다. */
    fun close(key: AppKey) {
        val index = current.indexOfLast { it.id == key.id }
        if (index > 0) {
            current.removeAt(index)
            dropUnusedResults()
        }
    }

    /** 시스템 뒤로 가기. 책 목록에서는 홈 탭으로 간다. */
    fun back() {
        if (current.size > 1) {
            current.removeAt(current.lastIndex)
            dropUnusedResults()
        } else {
            tabState.value = AppTab.HOME
        }
    }

    fun selectTab(from: AppKey, selected: AppTab) {
        if (top == from) tabState.value = selected
    }

    /** 문장을 저장했다. 저장 흐름의 화면은 남기지 않고 책장의 저장 완료 상태로 간다. */
    fun finishSave(from: AppKey, bookId: String, quoteIds: List<String>) {
        if (top != from) return
        popToRoot(home)
        popToRoot(books)
        books.add(AppKey.BookDetail(bookId, quoteIds))
        tabState.value = AppTab.BOOKS
        dropUnusedResults()
    }

    /** 문장을 저장하던 중에 고른 책을 들고 부른 화면으로 돌아간다. */
    fun returnPickedBook(from: AppKey, bookId: String) {
        if (top != from) return
        current.removeAt(current.lastIndex)
        // 직접 등록에서 고르면 그 아래의 책 추가도 함께 닫는다.
        if (from is AppKey.BookRegister && top is AppKey.BookAdd) {
            current.removeAt(current.lastIndex)
        }
        update(top) { it.copy(pickedBookId = bookId) }
        dropUnusedResults()
    }

    /** 새로 등록한 책의 상세를 직접 등록 자리에 연다. */
    fun openRegisteredBook(from: AppKey, bookId: String) {
        if (top != from) return
        current[current.lastIndex] = AppKey.BookDetail(bookId, emptyList())
        dropUnusedResults()
    }

    fun pickBook(target: AppKey, bookId: String) {
        if (current.any { it.id == target.id }) update(target) { it.copy(pickedBookId = bookId) }
    }

    fun consumePickedBook(key: AppKey) = consume(key) { it.copy(pickedBookId = null) }

    fun consumeDeletedQuote(key: AppKey) =
        consume(key) { it.copy(deletedQuoteId = null, deletionId = null) }

    fun consumeEdited(key: AppKey) = consume(key) { it.copy(isEdited = false) }

    /** 화면 [target]이 지운 문장의 되돌리기를 맡는다. */
    fun deliverDeletedQuote(target: AppKey, quoteId: String, deletionId: Long) =
        update(target) { it.copy(deletedQuoteId = quoteId, deletionId = deletionId) }

    /**
     * 문장을 지운 상세를 닫는다. 아래 화면이 되돌리기를 맡으면 true다.
     * false면 부른 쪽이 되돌리기를 맡아야 한다.
     */
    fun closeDeletedQuote(from: AppKey, quoteId: String, deletionId: Long): Boolean {
        if (top != from || current.size == 1) return false
        current.removeAt(current.lastIndex)
        dropUnusedResults()
        val receiver = top
        if (receiver !is AppKey.BookDetail && receiver !is AppKey.QuoteList) return false
        deliverDeletedQuote(receiver, quoteId, deletionId)
        return true
    }

    fun closeEdited(from: AppKey) {
        if (top != from || current.size == 1) return
        current.removeAt(current.lastIndex)
        update(top) { it.copy(isEdited = true) }
        dropUnusedResults()
    }

    /** 책의 상세가 이미 아래에 있으면 거기까지 닫고, 없거나 위에 작성 화면이 있으면 새로 연다. */
    fun openBook(from: AppKey, bookId: String) {
        if (top != from) return
        val index = current.indexOfLast { it is AppKey.BookDetail && it.bookId == bookId }
        // 쓰던 내용을 버리지 않으려면 작성 화면은 닫지 않고 위에 연다.
        if (index < 0 || current.drop(index + 1).any(AppKey::isWriting)) {
            current.add(AppKey.BookDetail(bookId, emptyList()))
            return
        }
        while (current.lastIndex > index) current.removeAt(current.lastIndex)
        dropUnusedResults()
    }

    /** 직접 입력에서 촬영으로 간다. 직접 입력은 남기지 않는다. */
    fun openCamera(from: AppKey.DirectInput) {
        if (top != from) return
        current.removeAt(current.lastIndex)
        if (top !is AppKey.Capture) current.add(AppKey.Capture(from.bookId))
        dropUnusedResults()
    }

    /** 지운 책의 상세를 닫는다. 아래에 작성 화면이 있으면 자기만 닫고, 없으면 책 목록으로 간다. */
    fun closeDeletedBook(from: AppKey) {
        if (top != from) return
        if ((home + books).any(AppKey::isWriting)) {
            close(from)
            return
        }
        popToRoot(home)
        popToRoot(books)
        tabState.value = AppTab.BOOKS
        dropUnusedResults()
    }

    /** 모든 기록을 지운 뒤 홈만 남긴다. */
    fun reset() {
        popToRoot(home)
        popToRoot(books)
        tabState.value = AppTab.HOME
        dropUnusedResults()
    }

    private fun popToRoot(stack: MutableList<AppKey>) {
        while (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    private fun update(key: AppKey, change: (EntryResult) -> EntryResult) {
        results.value = results.value + (key.id to change(result(key)))
    }

    private fun consume(key: AppKey, change: (EntryResult) -> EntryResult) {
        if (key.id in results.value) update(key, change)
    }

    private fun dropUnusedResults() {
        val usedIds = (home + books).mapTo(mutableSetOf(), AppKey::id)
        if (results.value.keys.any { it !in usedIds }) {
            results.value = results.value.filterKeys { it in usedIds }
        }
    }
}

/** 저장하지 않은 입력이 있을 수 있는 화면. */
private val AppKey.isWriting: Boolean
    get() = when (this) {
        is AppKey.BookRegister,
        is AppKey.DirectInput,
        is AppKey.EditBook,
        is AppKey.QuoteEdit,
        is AppKey.QuoteSave,
        is AppKey.Review,
        is AppKey.Underline,
        -> true

        else -> false
    }
