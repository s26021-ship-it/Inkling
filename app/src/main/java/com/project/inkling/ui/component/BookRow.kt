package com.project.inkling.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.data.cover.BookCoverImage
import com.project.inkling.ui.theme.InklingCoverColor
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/** [BookRow]의 오른쪽 모양과 누를 때의 동작. */
@Immutable
sealed interface BookRowState {
    /** 검색 결과에서 고르는 버튼("추가", "선택"). [onBookClick]은 버튼을 뺀 나머지를 누를 때다. */
    data class Action(
        val label: String,
        val onActionClick: () -> Unit,
        val onBookClick: (() -> Unit)? = null,
    ) : BookRowState

    /** 이미 책장에 담은 검색 결과. */
    data class OnShelf(val onClick: () -> Unit) : BookRowState

    /** 책 하나를 고르는 목록의 한 줄. 목록에 `Modifier.selectableGroup()`을 적용한다. */
    data class Selectable(val isSelected: Boolean, val onClick: () -> Unit) : BookRowState

    /** 다른 화면으로 가는 한 줄. */
    data class Navigate(val onClick: () -> Unit) : BookRowState
}

/** 검색 결과와 선택 목록에 쓰는 책 한 줄. [publication]("민음사, 2000")은 검색 결과에서만 보인다. */
@Composable
fun BookRow(
    title: String,
    author: String,
    coverColor: InklingCoverColor?,
    state: BookRowState,
    modifier: Modifier = Modifier,
    publication: String? = null,
    coverImage: BookCoverImage? = null,
) {
    when (state) {
        is BookRowState.Action -> ResultRow(
            modifier = modifier,
            book = { bookModifier ->
                ResultBook(
                    title = title,
                    author = author,
                    publication = publication,
                    coverColor = coverColor,
                    coverImage = coverImage,
                    modifier = bookModifier.optionalClick(RectangleShape, state.onBookClick),
                )
            },
            trailing = {
                // 버튼만 따로 읽히므로 어느 책인지 함께 알린다.
                val description = stringResource(R.string.book_action_description, title, state.label)
                InklingTintButton(
                    text = state.label,
                    onClick = state.onActionClick,
                    modifier = Modifier.semantics { contentDescription = description },
                )
            },
        )

        is BookRowState.OnShelf -> ResultRow(
            modifier = modifier.clickable(role = Role.Button, onClick = state.onClick),
            book = { bookModifier ->
                ResultBook(title, author, publication, coverColor, coverImage, bookModifier)
            },
            trailing = { OnShelfMark() },
        )

        is BookRowState.Selectable -> CompactRow(
            title = title,
            author = author,
            coverColor = coverColor,
            coverImage = coverImage,
            modifier = modifier
                .clip(InklingTheme.shapes.md)
                .background(
                    if (state.isSelected) InklingTheme.colors.surface.tint else Color.Transparent,
                )
                .selectable(
                    selected = state.isSelected,
                    role = Role.RadioButton,
                    onClick = state.onClick,
                ),
            icon = InklingIcons.Check.takeIf { state.isSelected },
            iconSize = CheckIconSize,
            iconTint = InklingTheme.colors.text.primary,
        )

        is BookRowState.Navigate -> CompactRow(
            title = title,
            author = author,
            coverColor = coverColor,
            coverImage = coverImage,
            modifier = modifier
                .clip(InklingTheme.shapes.md)
                .clickable(role = Role.Button, onClick = state.onClick),
            icon = InklingIcons.Forward,
            iconSize = ForwardIconSize,
            iconTint = InklingTheme.colors.text.secondary,
        )
    }
}

/** 글꼴이 크면 [trailing]을 글 아래로 내려 제목이 폭을 다 쓰게 한다. */
@Composable
private fun ResultRow(
    book: @Composable (Modifier) -> Unit,
    trailing: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = InklingTheme.spacing
    if (isLargeFontScale()) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.space8),
        ) {
            book(Modifier.fillMaxWidth())
            Box(Modifier.padding(start = BookCoverSize.Medium.width + spacing.space16)) {
                trailing()
            }
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.space16),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            book(Modifier.weight(1f))
            trailing()
        }
    }
}

@Composable
private fun ResultBook(
    title: String,
    author: String,
    publication: String?,
    coverColor: InklingCoverColor?,
    coverImage: BookCoverImage?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BookCover(title, author, coverColor, BookCoverSize.Medium, image = coverImage)
        BookText(
            title = title,
            author = author,
            modifier = Modifier.weight(1f),
            detail = publication,
        )
    }
}

@Composable
private fun OnShelfMark() {
    val contentColor = InklingTheme.colors.text.accent
    Row(
        horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(InklingIcons.Check),
            contentDescription = null,
            modifier = Modifier.size(OnShelfIconSize),
            tint = contentColor,
        )
        Text(
            text = stringResource(R.string.book_on_shelf),
            color = contentColor,
            style = InklingTheme.typography.labelSm.breakingAtSpaces(),
        )
    }
}

@Composable
private fun CompactRow(
    title: String,
    author: String,
    coverColor: InklingCoverColor?,
    coverImage: BookCoverImage?,
    @DrawableRes icon: Int?,
    iconSize: Dp,
    iconTint: Color,
    modifier: Modifier = Modifier,
) {
    val spacing = InklingTheme.spacing
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = CompactRowMinHeight)
            .padding(spacing.space8),
        horizontalArrangement = Arrangement.spacedBy(spacing.space12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BookCover(title, author, coverColor, BookCoverSize.XSmall, image = coverImage)
        BookText(title = title, author = author, modifier = Modifier.weight(1f))
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(iconSize),
                tint = iconTint,
            )
        }
    }
}

private val CompactRowMinHeight = 60.dp
private val OnShelfIconSize = 18.dp
private val CheckIconSize = 24.dp
private val ForwardIconSize = 20.dp
