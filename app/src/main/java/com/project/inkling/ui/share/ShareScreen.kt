package com.project.inkling.ui.share

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.component.ColorPalette
import com.project.inkling.ui.component.ColorPickerSheet
import com.project.inkling.ui.component.InklingBottomActionBar
import com.project.inkling.ui.component.InklingButtonAction
import com.project.inkling.ui.component.InklingEmptyState
import com.project.inkling.ui.component.InklingFieldLabel
import com.project.inkling.ui.component.InklingIconButton
import com.project.inkling.ui.component.InklingToastHost
import com.project.inkling.ui.component.InklingToastMessage
import com.project.inkling.ui.component.InklingToggleMenuRow
import com.project.inkling.ui.component.InklingTopBar
import com.project.inkling.ui.component.LargeFontPreview
import com.project.inkling.ui.component.LongPreviewTitle
import com.project.inkling.ui.component.ShareCard
import com.project.inkling.ui.component.inklingContentWidth
import com.project.inkling.ui.format.shareSourceText
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/** @param cardLayer 저장하고 공유할 1080x1350 카드를 그려 둘 곳. Preview처럼 내보내지 않으면 null이다. */
@Composable
fun ShareScreen(
    uiState: ShareUiState,
    onBackClick: () -> Unit,
    onBackgroundSelected: (Color) -> Unit,
    onCustomColorClick: () -> Unit,
    onColorPickerDismissed: () -> Unit,
    onPageIncludedChange: (Boolean) -> Unit,
    onThoughtIncludedChange: (Boolean) -> Unit,
    onSaveClick: () -> Unit,
    onShareClick: () -> Unit,
    onNoticeDismissed: (noticeId: Long) -> Unit,
    modifier: Modifier = Modifier,
    cardLayer: GraphicsLayer? = null,
) {
    val content = uiState as? ShareUiState.Content
    Scaffold(
        modifier = modifier,
        topBar = {
            InklingTopBar(
                title = stringResource(R.string.share_title),
                navigationIcon = {
                    InklingIconButton(
                        icon = InklingIcons.Back,
                        contentDescription = stringResource(R.string.share_back),
                        onClick = onBackClick,
                    )
                },
            )
        },
        bottomBar = {
            if (content != null) {
                InklingBottomActionBar(
                    primaryAction = InklingButtonAction(
                        text = stringResource(R.string.share_send),
                        onClick = onShareClick,
                    ),
                    secondaryAction = InklingButtonAction(
                        text = stringResource(R.string.share_save_image),
                        onClick = onSaveClick,
                    ),
                )
            }
        },
        containerColor = InklingTheme.colors.bg.page,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
        val bodyModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .consumeWindowInsets(innerPadding)
        when (uiState) {
            ShareUiState.Loading -> Box(bodyModifier)
            ShareUiState.NotFound -> MissingQuoteBody(onBackClick, bodyModifier)
            is ShareUiState.Content -> {
                if (cardLayer != null) ExportCard(uiState, cardLayer)
                ShareBody(
                    content = uiState,
                    onBackgroundSelected = onBackgroundSelected,
                    onCustomColorClick = onCustomColorClick,
                    onPageIncludedChange = onPageIncludedChange,
                    onThoughtIncludedChange = onThoughtIncludedChange,
                    modifier = bodyModifier,
                )
            }
        }
        val notice = content?.notice
        InklingToastHost(
            toast = notice?.let { InklingToastMessage(it.id, stringResource(it.message)) },
            onAction = {},
            onDismiss = { onNoticeDismissed(it.id) },
            contentPadding = innerPadding,
        )
    }

    if (content?.isColorPickerOpen == true) {
        ColorPickerSheet(
            initialColor = Color(content.backgroundArgb),
            guide = stringResource(R.string.share_color_guide),
            onColorConfirmed = onBackgroundSelected,
            onDismissRequest = onColorPickerDismissed,
        )
    }
}

@Composable
private fun ShareBody(
    content: ShareUiState.Content,
    onBackgroundSelected: (Color) -> Unit,
    onCustomColorClick: () -> Unit,
    onPageIncludedChange: (Boolean) -> Unit,
    onThoughtIncludedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = InklingTheme.spacing
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .inklingContentWidth()
            .padding(horizontal = spacing.space20)
            .padding(top = spacing.space8, bottom = spacing.space24),
        verticalArrangement = Arrangement.spacedBy(spacing.space24),
    ) {
        QuoteShareCard(content, Modifier.align(Alignment.CenterHorizontally))
        Column(verticalArrangement = Arrangement.spacedBy(spacing.space8)) {
            InklingFieldLabel(text = stringResource(R.string.share_background))
            ColorPalette(
                selectedColor = Color(content.backgroundArgb),
                onColorSelected = onBackgroundSelected,
                onCustomClick = onCustomColorClick,
            )
        }
        Column {
            InklingToggleMenuRow(
                icon = null,
                label = stringResource(R.string.share_include_page),
                checked = content.isPageIncluded,
                onCheckedChange = onPageIncludedChange,
                enabled = content.page != null,
            )
            InklingToggleMenuRow(
                icon = null,
                label = stringResource(R.string.share_include_thought),
                checked = content.isThoughtIncluded,
                onCheckedChange = onThoughtIncludedChange,
                enabled = content.thought != null,
            )
        }
    }
}

@Composable
private fun QuoteShareCard(content: ShareUiState.Content, modifier: Modifier = Modifier) {
    ShareCard(
        quote = content.quote,
        source = shareSourceText(
            title = content.bookTitle,
            author = content.author,
            page = content.page.takeIf { content.isPageIncluded },
        ),
        background = Color(content.backgroundArgb),
        modifier = modifier,
        thought = content.thought.takeIf { content.isThoughtIncluded },
    )
}

/** 화면에는 보이지 않고, 기기 밀도와 상관없이 1080x1350으로 그려 [layer]에 담는다. */
@Composable
private fun ExportCard(content: ShareUiState.Content, layer: GraphicsLayer) {
    val exportDensity = Density(
        density = EXPORT_WIDTH_PX / ExportCardWidth.value,
        fontScale = 1f,
    )
    Box(
        Modifier
            .size(0.dp)
            .wrapContentSize(Alignment.TopStart, unbounded = true)
            .clearAndSetSemantics {},
    ) {
        CompositionLocalProvider(LocalDensity provides exportDensity) {
            QuoteShareCard(
                content = content,
                modifier = Modifier
                    .width(ExportCardWidth)
                    // 화면에는 그리지 않고 layer에만 기록한다.
                    .drawWithContent {
                        layer.record { this@drawWithContent.drawContent() }
                    },
            )
        }
    }
}

@Composable
private fun MissingQuoteBody(onBackClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(InklingTheme.spacing.space20),
        contentAlignment = Alignment.Center,
    ) {
        InklingEmptyState(
            icon = InklingIcons.Bookmark,
            title = stringResource(R.string.share_missing_title),
            description = stringResource(R.string.share_missing_description),
            action = InklingButtonAction(
                text = stringResource(R.string.share_missing_action),
                onClick = onBackClick,
            ),
        )
    }
}

internal const val EXPORT_WIDTH_PX = 1080f

// 공유 카드의 기준 폭과 같아야 글자와 선이 화면의 카드와 같은 비율이다.
private val ExportCardWidth = 280.dp

@Composable
private fun ShareScreenPreviewContent(uiState: ShareUiState) {
    InklingTheme {
        ShareScreen(uiState, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}

private val PreviewContent = ShareUiState.Content(
    quote = "새는 알에서\n나오려고 투쟁한다.\n알은 세계이다.",
    bookTitle = "데미안",
    author = "헤르만 헤세",
    page = 98,
    thought = "나를 가두던 껍질을 깨야 새로운 내가 된다는 말.",
    backgroundArgb = 0xFF1F2A44.toInt(),
    isPageIncluded = true,
    isThoughtIncluded = false,
)

@Preview(name = "8-1248 공유 카드", widthDp = 390, heightDp = 909)
@LargeFontPreview
@Composable
private fun ShareContentPreview() = ShareScreenPreviewContent(PreviewContent)

@Preview(name = "쪽수와 생각 없음, 저자 없음", widthDp = 320, heightDp = 640, fontScale = 2f)
@Composable
private fun ShareWithoutOptionsPreview() = ShareScreenPreviewContent(
    PreviewContent.copy(author = "", page = null, thought = null, isPageIncluded = false),
)

@Preview(name = "문장 없음", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun ShareMissingPreview() = ShareScreenPreviewContent(ShareUiState.NotFound)

@LargeFontPreview
@Composable
private fun ShareLongTitlePreview() =
    ShareScreenPreviewContent(PreviewContent.copy(bookTitle = LongPreviewTitle))

@LargeFontPreview
@Composable
private fun ShareLoadingPreview() =
    ShareScreenPreviewContent(ShareUiState.Loading)

@LargeFontPreview
@Composable
private fun ShareColorPickerPreview() =
    ShareScreenPreviewContent(PreviewContent.copy(isColorPickerOpen = true))

@LargeFontPreview
@Composable
private fun ShareExportingPreview() =
    ShareScreenPreviewContent(PreviewContent.copy(pendingExport = ShareExport.Share))

@LargeFontPreview
@Composable
private fun ShareSavedNoticePreview() = ShareScreenPreviewContent(
    PreviewContent.copy(notice = ShareNotice(1, ShareNotice.IMAGE_SAVED)),
)

@LargeFontPreview
@Composable
private fun ShareSaveFailedNoticePreview() = ShareScreenPreviewContent(
    PreviewContent.copy(notice = ShareNotice(1, ShareNotice.IMAGE_SAVE_FAILED)),
)
