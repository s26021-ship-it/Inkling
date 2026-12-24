package com.project.inkling.ui.quote.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.project.inkling.R
import com.project.inkling.ui.component.InklingDivider
import com.project.inkling.ui.component.InklingMenuRow
import com.project.inkling.ui.component.InklingSheet
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

@Composable
internal fun QuoteMoreSheet(
    quote: String,
    onDismiss: () -> Unit,
    onAction: (QuoteMoreAction) -> Unit,
) {
    // 시트를 열 때마다 새로 만들어 지난 선택이 남지 않는다.
    val selection = remember { MoreSelection() }
    InklingSheet(
        title = stringResource(R.string.quote_more),
        onDismissRequest = {
            val action = selection.take()
            onDismiss()
            if (action != null) onAction(action)
        },
        contentSpacing = InklingTheme.spacing.space8,
    ) { close ->
        QuoteMoreContent(
            quote = quote,
            onSelect = { action ->
                if (selection.select(action)) close()
            },
            modifier = Modifier.onGloballyPositioned {
                selection.onSheetMoved(it.positionInWindow().y)
            },
        )
    }
}

@Composable
internal fun QuoteMoreContent(
    quote: String,
    onSelect: (QuoteMoreAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        Text(
            text = quote.replace(LineBreaks, " "),
            color = InklingTheme.colors.text.secondary,
            style = InklingTheme.typography.captionMd,
            maxLines = PREVIEW_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(InklingTheme.spacing.space8))
        InklingMenuRow(
            icon = InklingIcons.Pen,
            label = stringResource(R.string.quote_edit_action),
            onClick = { onSelect(QuoteMoreAction.EDIT) },
        )
        InklingMenuRow(
            icon = InklingIcons.Share,
            label = stringResource(R.string.quote_menu_share),
            onClick = { onSelect(QuoteMoreAction.SHARE) },
        )
        InklingMenuRow(
            icon = InklingIcons.Copy,
            label = stringResource(R.string.quote_menu_copy),
            onClick = { onSelect(QuoteMoreAction.COPY) },
        )
        InklingDivider()
        InklingMenuRow(
            icon = InklingIcons.Trash,
            label = stringResource(R.string.quote_menu_delete),
            onClick = { onSelect(QuoteMoreAction.DELETE) },
            isDestructive = true,
        )
    }
}

private val LineBreaks = Regex("""\s*\n\s*""")
private const val PREVIEW_MAX_LINES = 2
