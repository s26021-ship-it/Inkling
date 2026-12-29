package com.project.inkling.ui.bookshelf.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.domain.ReadingStatus
import com.project.inkling.ui.component.BookCover
import com.project.inkling.ui.component.BookCoverSize
import com.project.inkling.ui.component.InklingButtonAction
import com.project.inkling.ui.component.InklingDialog
import com.project.inkling.ui.component.InklingDivider
import com.project.inkling.ui.component.InklingMenuRow
import com.project.inkling.ui.component.InklingSheet
import com.project.inkling.ui.component.StatusRow
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.rememberSheetChoice
import com.project.inkling.ui.format.labelRes
import com.project.inkling.ui.format.toInklingCoverColor
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

internal enum class MoreMenuAction { EDIT_REVIEW, EDIT_INFO, DELETE }

/** 책 더보기 시트. 고른 메뉴는 시트가 다 내려간 뒤 [onDismissRequest]에 넘긴다. */
@Composable
internal fun BookMoreSheet(
    book: BookDetailBook,
    onDismissRequest: (MoreMenuAction?) -> Unit,
) {
    val choice = rememberSheetChoice<MoreMenuAction>()
    InklingSheet(
        title = stringResource(R.string.bookshelf_more),
        onDismissRequest = { onDismissRequest(choice.chosen) },
    ) { close ->
        // 닫히는 동안 다른 메뉴를 눌러도 처음 고른 것만 따른다.
        val choose = { action: MoreMenuAction ->
            if (choice.choose(action)) close()
        }
        Column(
            modifier = choice.tracker,
            verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space12),
        ) {
            SheetBook(book)
            Column {
                InklingMenuRow(
                    icon = InklingIcons.Pen,
                    label = stringResource(R.string.bookshelf_menu_edit_review),
                    onClick = { choose(MoreMenuAction.EDIT_REVIEW) },
                )
                InklingMenuRow(
                    icon = InklingIcons.Info,
                    label = stringResource(R.string.bookshelf_menu_edit_info),
                    onClick = { choose(MoreMenuAction.EDIT_INFO) },
                )
                InklingDivider()
                InklingMenuRow(
                    icon = InklingIcons.Trash,
                    label = stringResource(R.string.bookshelf_menu_delete),
                    onClick = { choose(MoreMenuAction.DELETE) },
                    isDestructive = true,
                )
            }
        }
    }
}

@Composable
private fun SheetBook(book: BookDetailBook) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = SheetBookHeight)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BookCover(
            title = book.title,
            author = book.author,
            color = book.coverColor.toInklingCoverColor(),
            image = book.coverImage,
            size = BookCoverSize.Small,
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = book.title,
                color = InklingTheme.colors.text.primary,
                style = InklingTheme.typography.labelMd.breakingAtSpaces(),
            )
            Text(
                text = book.author.ifBlank { stringResource(R.string.unknown_author) },
                color = InklingTheme.colors.text.secondary,
                style = InklingTheme.typography.captionMd.breakingAtSpaces(),
            )
        }
    }
}

/** 독서 상태 시트. 누르면 바로 바꾸고 닫는다. */
@Composable
internal fun ReadingStatusSheet(
    selectedStatus: ReadingStatus,
    onStatusSelected: (ReadingStatus) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val choice = rememberSheetChoice<ReadingStatus>()
    InklingSheet(
        title = stringResource(R.string.reading_status),
        onDismissRequest = onDismissRequest,
    ) { close ->
        Column(
            modifier = choice.tracker,
            verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space12),
        ) {
            Column(
                modifier = Modifier.selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space4),
            ) {
                ReadingStatus.entries.forEach { status ->
                    StatusRow(
                        label = stringResource(status.labelRes),
                        selected = status == selectedStatus,
                        onClick = {
                            if (choice.choose(status)) {
                                onStatusSelected(status)
                                close()
                            }
                        },
                    )
                }
            }
            Text(
                text = stringResource(R.string.bookshelf_status_guide),
                modifier = Modifier.fillMaxWidth(),
                color = InklingTheme.colors.text.secondary,
                style = InklingTheme.typography.captionMd.breakingAtSpaces(),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun DeleteBookDialog(
    title: String,
    quoteCount: Int,
    hasReview: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val description = when {
        quoteCount > 0 && hasReview ->
            stringResource(R.string.bookshelf_delete_quotes_and_review, quoteCount.toString())

        quoteCount > 0 ->
            stringResource(R.string.bookshelf_delete_quotes, quoteCount.toString())

        hasReview -> stringResource(R.string.bookshelf_delete_review)
        else -> stringResource(R.string.bookshelf_delete_plain)
    }
    InklingDialog(
        title = stringResource(R.string.bookshelf_delete_title, title, objectParticle(title)),
        description = description,
        confirmAction = InklingButtonAction(
            text = stringResource(R.string.bookshelf_delete_confirm),
            onClick = onConfirm,
        ),
        dismissAction = InklingButtonAction(
            text = stringResource(R.string.bookshelf_cancel),
            onClick = onDismiss,
        ),
        onDismissRequest = onDismiss,
        isDestructive = true,
    )
}

/** [word] 뒤에 붙는 "을" 또는 "를". 읽는 법을 알 수 없는 글자면 "을(를)"이다. */
internal fun objectParticle(word: String): String {
    val last = word.lastOrNull { it.isLetterOrDigit() } ?: return UNKNOWN_PARTICLE
    return when (last) {
        in '가'..'힣' -> if ((last - '가') % HANGUL_FINALS == 0) "를" else "을"
        // 영, 일, 삼, 육, 칠, 팔은 받침이 있다.
        in "013678" -> "을"
        in "2459" -> "를"
        else -> UNKNOWN_PARTICLE
    }
}

private const val HANGUL_FINALS = 28
private const val UNKNOWN_PARTICLE = "을(를)"
private val SheetBookHeight = 72.dp
