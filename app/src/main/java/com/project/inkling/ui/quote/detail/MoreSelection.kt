package com.project.inkling.ui.quote.detail

internal enum class QuoteMoreAction { EDIT, SHARE, COPY, DELETE }

/**
 * 더보기 시트에서 고른 동작. 시트가 다 내려간 뒤에 실행한다.
 *
 * 내려가던 시트가 다시 올라오면(끌어올리거나 누른 경우) 고른 것을 버려,
 * 나중에 X로 닫을 때 실행되지 않게 한다. 내려가는 중의 두 번째 선택은 받지 않는다.
 */
internal class MoreSelection {
    private var selected: QuoteMoreAction? = null
    private var sheetTop: Float? = null

    fun select(action: QuoteMoreAction): Boolean {
        if (selected != null) return false
        selected = action
        return true
    }

    fun onSheetMoved(top: Float) {
        val previousTop = sheetTop
        if (previousTop != null && top < previousTop - MOVE_TOLERANCE_PX) selected = null
        sheetTop = top
    }

    fun take(): QuoteMoreAction? = selected.also { selected = null }

    private companion object {
        const val MOVE_TOLERANCE_PX = 1f
    }
}
