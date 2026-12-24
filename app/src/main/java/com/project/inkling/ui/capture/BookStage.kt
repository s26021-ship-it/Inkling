package com.project.inkling.ui.capture

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.inklingContentWidth
import com.project.inkling.ui.component.snapToLineHeight
import com.project.inkling.ui.theme.InklingTheme

/** 안내 글과 펼친 책. 옅은 바탕은 화면 끝까지 채운다. */
@Composable
internal fun BookStage(
    uiState: UnderlineUiState,
    actions: UnderlineActions,
    scrollRequest: ScrollRequest?,
    canScrollScreen: () -> Boolean,
    modifier: Modifier = Modifier,
) {
    val spacing = InklingTheme.spacing
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(InklingTheme.colors.surface.tint)
            .horizontalSafeDrawingPadding()
            .inklingContentWidth()
            .padding(
                start = spacing.space20,
                top = spacing.space12,
                end = spacing.space20,
                bottom = spacing.space20,
            ),
    ) {
        val hintStyle = InklingTheme.typography.bodySm
        Text(
            text = stringResource(R.string.capture_underline_guide),
            modifier = Modifier
                .fillMaxWidth()
                .snapToLineHeight(hintStyle),
            color = InklingTheme.colors.text.secondary,
            style = hintStyle.breakingAtSpaces(),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(spacing.space12))
        OpenBook(
            uiState = uiState,
            actions = actions,
            scrollRequest = scrollRequest,
            canScrollScreen = canScrollScreen,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun OpenBook(
    uiState: UnderlineUiState,
    actions: UnderlineActions,
    scrollRequest: ScrollRequest?,
    canScrollScreen: () -> Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = InklingTheme.colors
    val shape = InklingTheme.shapes.sm
    Row(
        modifier = modifier
            .fillMaxWidth()
            .dropShadow(shape, InklingTheme.shadows.floating)
            .clip(shape)
            .background(colors.surface.card),
    ) {
        BookEdge(Modifier.width(SpineEdgeWidth).background(colors.surface.selected))
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(
                    Brush.horizontalGradient(
                        0f to colors.border.default,
                        PAGE_SHADE_END to colors.surface.card,
                    ),
                )
                .padding(bottom = InklingTheme.spacing.space8),
        ) {
            val page = uiState.page
            if (page != null) {
                PageContent(page, uiState, actions, scrollRequest, canScrollScreen)
            }
        }
        BookEdge(Modifier.width(PageEdgeWidth).background(colors.surface.tint))
        BookEdge(Modifier.width(PageEdgeWidth).background(colors.surface.selected))
    }
}

@Composable
private fun BookEdge(modifier: Modifier) {
    Spacer(modifier.fillMaxHeight())
}

/** 글이 책보다 길면 글만 스크롤하고 쪽수는 아래에 남긴다. */
@Composable
private fun ColumnScope.PageContent(
    page: BookPage,
    uiState: UnderlineUiState,
    actions: UnderlineActions,
    scrollRequest: ScrollRequest?,
    canScrollScreen: () -> Boolean,
) {
    val scrollState = rememberScrollState()
    BoxWithConstraints(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
    ) {
        HighlightablePage(
            page = page,
            board = uiState.board,
            tool = uiState.tool,
            actions = actions,
            scrollState = scrollState,
            viewportHeight = constraints.maxHeight,
            scrollRequest = scrollRequest,
            canScrollScreen = canScrollScreen,
            modifier = Modifier.verticalScroll(scrollState),
        )
    }
    val pageNumber = page.pageNumber
    if (pageNumber != null) {
        Text(
            text = pageNumber.toString(),
            // 본문과 같은 가운데에 둔다.
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = InklingTheme.spacing.space32),
            color = InklingTheme.colors.text.secondary,
            style = InklingTheme.typography.quotePage,
            textAlign = TextAlign.Center,
        )
    }
}

private const val PAGE_SHADE_END = 0.07f
private val SpineEdgeWidth = 12.dp
private val PageEdgeWidth = 3.dp
