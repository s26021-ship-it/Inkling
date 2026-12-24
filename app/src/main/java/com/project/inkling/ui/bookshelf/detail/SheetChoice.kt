package com.project.inkling.ui.bookshelf.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow

/**
 * 시트에서 고른 것. 닫히는 동안의 두 번째 탭은 무시한다.
 *
 * 내려가던 시트를 다시 끌어올리면 닫기가 취소되므로, 본문이 제자리로 돌아오면 고른 것을 잊는다.
 */
internal class SheetChoice<T : Any> {
    var chosen: T? by mutableStateOf(null)
        private set

    private var restingTop: Float? = null
    private var hasMovedDown = false

    fun choose(choice: T): Boolean {
        if (chosen != null) return false
        chosen = choice
        return true
    }

    // 시트 본문의 가장 바깥에 붙여 위치를 지켜본다.
    val tracker: Modifier = Modifier.onGloballyPositioned { coordinates ->
        val top = coordinates.positionInWindow().y
        val resting = restingTop
        when {
            chosen == null || resting == null -> {
                restingTop = top
                hasMovedDown = false
            }

            top > resting + POSITION_SLOP_PX -> hasMovedDown = true

            hasMovedDown -> {
                chosen = null
                hasMovedDown = false
            }
        }
    }
}

@Composable
internal fun <T : Any> rememberSheetChoice(): SheetChoice<T> = remember { SheetChoice() }

private const val POSITION_SLOP_PX = 1f
