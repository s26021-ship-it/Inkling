package com.project.inkling.ui.capture

import androidx.compose.runtime.Immutable

@Immutable
data class UnderlineUiState(
    val page: BookPage? = null,
    val board: HighlightBoard = HighlightBoard(),
    val tool: UnderlineTool = UnderlineTool.PEN,
    val canUndo: Boolean = false,
    val isLeaveDialogVisible: Boolean = false,
    val isPageMissing: Boolean = false,
) {
    /** 담은 순서대로의 문장. */
    val quotes: List<PickedQuote>
        get() {
            val pageText = page?.text ?: return emptyList()
            return board.highlights.map { PickedQuote(it.id, quoteText(pageText, it.span)) }
        }
}

@Immutable
data class PickedQuote(val id: Int, val text: String)

enum class UnderlineTool { PEN, ERASER }
