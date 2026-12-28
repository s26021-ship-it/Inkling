package com.project.inkling.ui.capture

import androidx.compose.runtime.Immutable
import com.project.inkling.data.cover.BookCoverImage
import com.project.inkling.data.cover.coverImage
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.domain.CoverColor
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@Immutable
data class SelectedBook(
    val id: String,
    val title: String,
    val author: String,
    val coverColor: CoverColor? = null,
    val coverImage: BookCoverImage? = null,
)

/** [chosenBookId]의 책. 없으면 마지막에 고른 책이다. 고른 적이 없거나 지워졌으면 null이다. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun observeSelectedBook(
    bookRepository: BookRepository,
    settingsRepository: SettingsRepository,
    chosenBookId: Flow<String?>,
): Flow<SelectedBook?> = chosenBookId
    .combine(settingsRepository.observeSettings()) { chosen, settings ->
        chosen ?: settings.lastSelectedBookId
    }
    .distinctUntilChanged()
    .flatMapLatest { bookId ->
        if (bookId == null) {
            flowOf(null)
        } else {
            bookRepository.observeBook(bookId).map { book ->
                book?.let {
                    SelectedBook(it.id, it.title, it.author, it.coverColor, it.coverImage)
                }
            }
        }
    }

internal const val STOP_TIMEOUT_MILLIS = 5_000L
