package com.project.inkling.ui.share

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.project.inkling.R

sealed interface ShareUiState {
    data object Loading : ShareUiState

    /** 문장이 지워졌거나 없다. */
    data object NotFound : ShareUiState

    @Immutable
    data class Content(
        val quote: String,
        val bookTitle: String,
        val author: String,
        val page: Int?,
        val thought: String?,
        val backgroundArgb: Int,
        val isPageIncluded: Boolean,
        val isThoughtIncluded: Boolean,
        val isColorPickerOpen: Boolean = false,
        // 화면이 카드를 그림으로 떠 주기를 기다리는 동작이다.
        val pendingExport: ShareExport? = null,
        // 화면이 공유 창에 넘길 그림의 주소다.
        val pendingShareUri: String? = null,
        val notice: ShareNotice? = null,
    ) : ShareUiState
}

enum class ShareExport { SaveImage, Share }

data class ShareNotice(
    val id: Long,
    @param:StringRes val message: Int,
) {
    companion object {
        val IMAGE_SAVED = R.string.share_image_saved
        val IMAGE_SAVE_FAILED = R.string.share_image_save_failed
        val SHARE_FAILED = R.string.share_failed
    }
}
