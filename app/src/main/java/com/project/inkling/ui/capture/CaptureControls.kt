package com.project.inkling.ui.capture

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.component.BookCover
import com.project.inkling.ui.component.BookCoverSize
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.darkSurfaceClick
import com.project.inkling.ui.component.isLargeFontScale
import com.project.inkling.ui.component.snapToLineHeight
import com.project.inkling.ui.format.toInklingCoverColor
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/** 사진 고르기, 셔터, 고른 책을 한 줄에 둔다. 글자가 크면 양옆 칸이 남는 폭을 나눠 쓴다. */
@Composable
internal fun CaptureControlRow(
    book: SelectedBook?,
    onPickPhotoClick: () -> Unit,
    onShutterClick: () -> Unit,
    onChooseBook: () -> Unit,
    modifier: Modifier = Modifier,
    isShutterEnabled: Boolean = true,
    isEnabled: Boolean = true,
) {
    val isLargeFont = isLargeFontScale()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = InklingTheme.spacing.space16),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        val sideModifier = if (isLargeFont) Modifier.weight(1f) else Modifier.width(SideColumnWidth)
        PickPhotoButton(onPickPhotoClick, isEnabled, sideModifier)
        ShutterButton(onClick = onShutterClick, isEnabled = isShutterEnabled)
        SelectedBookButton(book, onChooseBook, isEnabled, sideModifier)
    }
}

@Composable
private fun PickPhotoButton(
    onClick: () -> Unit,
    isEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    SideButton(
        onClick = onClick,
        isEnabled = isEnabled,
        modifier = modifier,
        tile = {
            Icon(
                painter = painterResource(InklingIcons.Image),
                contentDescription = null,
                modifier = Modifier.size(TileIconSize),
                tint = InklingTheme.colors.text.inverse,
            )
        },
    ) {
        val style = InklingTheme.typography.captionSm
        Text(
            text = stringResource(R.string.capture_pick_photo),
            modifier = Modifier.snapToLineHeight(style),
            color = InklingTheme.colors.text.inverse,
            style = style.breakingAtSpaces(),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SelectedBookButton(
    book: SelectedBook?,
    onClick: () -> Unit,
    isEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    SideButton(
        onClick = onClick,
        isEnabled = isEnabled,
        modifier = modifier,
        onClickLabel = stringResource(R.string.capture_choose_book_action),
        tile = {
            BookCover(
                title = book?.title.orEmpty(),
                author = book?.author.orEmpty(),
                color = book?.coverColor.toInklingCoverColor(),
                image = book?.coverImage,
                size = BookCoverSize.XSmall,
            )
        },
    ) {
        val style = InklingTheme.typography.captionSm
        val title: @Composable (Modifier) -> Unit = { titleModifier ->
            Text(
                text = book?.title ?: stringResource(R.string.capture_choose_book),
                modifier = titleModifier.snapToLineHeight(style),
                color = InklingTheme.colors.text.inverse,
                style = style.breakingAtSpaces(),
                textAlign = TextAlign.Center,
                maxLines = if (isLargeFontScale()) 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val downIcon: @Composable () -> Unit = {
            if (book != null) {
                Icon(
                    painter = painterResource(InklingIcons.Down),
                    contentDescription = null,
                    modifier = Modifier.size(BookTitleIconSize),
                    tint = InklingTheme.colors.text.inverse,
                )
            }
        }
        // 글자가 커 이름이 두 줄이 되면 옆에 둔 화살표가 멀어져 아래에 둔다.
        if (isLargeFontScale()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                title(Modifier)
                downIcon()
            }
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(BookTitleIconGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                title(Modifier.weight(1f, fill = false))
                downIcon()
            }
        }
    }
}

/** 작은 칸과 그 아래 이름. 둘을 합친 전체가 누르는 영역이다. */
@Composable
private fun SideButton(
    onClick: () -> Unit,
    tile: @Composable BoxScope.() -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    onClickLabel: String? = null,
    label: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(InklingTheme.shapes.md)
            .alpha(if (isEnabled) 1f else DISABLED_ALPHA)
            .darkSurfaceClick(
                enabled = isEnabled,
                onClickLabel = onClickLabel,
                onClick = onClick,
            )
            .padding(top = InklingTheme.spacing.space16),
        verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(TileSize)
                .background(InklingTheme.colors.surface.onDark, InklingTheme.shapes.md),
            contentAlignment = Alignment.Center,
            content = tile,
        )
        label()
    }
}

@Composable
private fun ShutterButton(
    onClick: () -> Unit,
    isEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val color = InklingTheme.colors.text.inverse
    val description = stringResource(R.string.capture_shutter)
    Canvas(
        modifier = modifier
            .size(ShutterSize)
            .clip(InklingTheme.shapes.full)
            .alpha(if (isEnabled) 1f else DISABLED_ALPHA)
            .clickable(enabled = isEnabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
    ) {
        drawCircle(color, radius = ShutterRingRadius.toPx(), style = Stroke(ShutterRingWidth.toPx()))
        drawCircle(color, radius = ShutterCoreRadius.toPx())
    }
}

@Composable
internal fun ManualInputButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color = InklingTheme.colors.text.inverse
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(InklingTheme.shapes.md)
            .background(InklingTheme.colors.decoration.underline)
            .darkSurfaceClick(onClick = onClick)
            .heightIn(min = ManualButtonHeight)
            .padding(horizontal = InklingTheme.spacing.space16),
        horizontalArrangement = Arrangement.spacedBy(
            space = InklingTheme.spacing.space8,
            alignment = Alignment.CenterHorizontally,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(InklingIcons.Pen),
            contentDescription = null,
            modifier = Modifier.size(ManualButtonIconSize),
            tint = color,
        )
        Text(
            text = stringResource(R.string.capture_manual_input),
            color = color,
            style = InklingTheme.typography.labelMd.breakingAtSpaces(),
            textAlign = TextAlign.Center,
        )
    }
}

private const val DISABLED_ALPHA = 0.38f
private val SideColumnWidth = 80.dp
private val TileSize = 48.dp
private val TileIconSize = 24.dp
private val BookTitleIconSize = 12.dp
private val BookTitleIconGap = 2.dp
private val ShutterSize = 80.dp
private val ShutterRingRadius = 38.dp
private val ShutterRingWidth = 4.dp
private val ShutterCoreRadius = 32.dp
private val ManualButtonHeight = 48.dp
private val ManualButtonIconSize = 20.dp
