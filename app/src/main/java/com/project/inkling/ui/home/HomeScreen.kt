package com.project.inkling.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.domain.CoverColor
import com.project.inkling.ui.component.BookCover
import com.project.inkling.ui.component.BookCoverSize
import com.project.inkling.ui.component.InklingBottomTabBar
import com.project.inkling.ui.component.InklingButtonAction
import com.project.inkling.ui.component.InklingDivider
import com.project.inkling.ui.component.InklingEmptyState
import com.project.inkling.ui.component.InklingSectionHeader
import com.project.inkling.ui.component.InklingTab
import com.project.inkling.ui.component.LargeFontPreview
import com.project.inkling.ui.component.LongPreviewTitle
import com.project.inkling.ui.component.RecentQuoteRow
import com.project.inkling.ui.component.RecordTile
import com.project.inkling.ui.component.UnderlinedQuote
import com.project.inkling.ui.component.UnderlinedQuoteStyle
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.darkSurfaceClick
import com.project.inkling.ui.component.inklingContentWidth
import com.project.inkling.ui.component.isLargeFontScale
import com.project.inkling.ui.component.snapToLineHeight
import com.project.inkling.ui.format.dateText
import com.project.inkling.ui.format.pageText
import com.project.inkling.ui.format.toInklingCoverColor
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingMotion
import com.project.inkling.ui.theme.InklingTheme
import java.time.LocalDate

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onOtherQuoteClick: () -> Unit,
    onQuoteClick: (quoteId: String) -> Unit,
    onShareClick: (quoteId: String) -> Unit,
    onProfileClick: () -> Unit,
    onBooksClick: () -> Unit,
    onAllQuotesClick: () -> Unit,
    onCaptureClick: () -> Unit,
    modifier: Modifier = Modifier,
    // 다른 화면에서 넘어온 토스트를 하단 바 위에 겹친다.
    bodyOverlay: @Composable (PaddingValues) -> Unit = {},
) {
    Scaffold(
        modifier = modifier,
        topBar = { HomeTopBar(onProfileClick) },
        bottomBar = {
            InklingBottomTabBar(
                selectedTab = InklingTab.Today,
                onTabSelected = { tab ->
                    when (tab) {
                        InklingTab.Today -> Unit
                        InklingTab.Capture -> onCaptureClick()
                        InklingTab.Books -> onBooksClick()
                    }
                },
            )
        },
        containerColor = InklingTheme.colors.bg.page,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
        val bodyModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .consumeWindowInsets(innerPadding)
        when (uiState) {
            // 읽기 전에 빈 화면을 잠깐 보이지 않는다.
            HomeUiState.Loading -> Box(bodyModifier)
            HomeUiState.Empty -> HomeEmptyBody(onCaptureClick, bodyModifier)
            is HomeUiState.Content -> HomeContentBody(
                content = uiState,
                onOtherQuoteClick = onOtherQuoteClick,
                onQuoteClick = onQuoteClick,
                onShareClick = onShareClick,
                onBooksClick = onBooksClick,
                onAllQuotesClick = onAllQuotesClick,
                modifier = bodyModifier,
            )
        }
        bodyOverlay(innerPadding)
    }
}

// 워드마크와 프로필 버튼이 있는 홈 전용 상단바라 InklingTopBar(뒤로, 제목)를 쓰지 않는다.
@Composable
private fun HomeTopBar(onProfileClick: () -> Unit) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.bg.page)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            )
            .inklingContentWidth()
            .heightIn(min = TopBarHeight)
            // 48dp 누르는 영역 안의 36dp 원이 오른쪽에서 20dp 떨어지게 한다.
            .padding(start = spacing.space20, end = ProfileEndPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.app_name),
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
            color = colors.text.brand,
            style = InklingTheme.typography.logoMd,
        )
        Box(
            modifier = Modifier
                .size(ProfileTouchSize)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = false, radius = ProfileTouchSize / 2),
                    role = Role.Button,
                    onClick = onProfileClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(ProfileCircleSize)
                    .border(LineWidth, colors.border.default, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(InklingIcons.User),
                    contentDescription = stringResource(R.string.home_profile),
                    modifier = Modifier.size(ProfileIconSize),
                    tint = colors.text.primary,
                )
            }
        }
    }
}

@Composable
private fun HomeContentBody(
    content: HomeUiState.Content,
    onOtherQuoteClick: () -> Unit,
    onQuoteClick: (quoteId: String) -> Unit,
    onShareClick: (quoteId: String) -> Unit,
    onBooksClick: () -> Unit,
    onAllQuotesClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = InklingTheme.spacing
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .inklingContentWidth()
            .padding(horizontal = spacing.space20)
            .padding(top = spacing.space8, bottom = spacing.space24),
        verticalArrangement = Arrangement.spacedBy(spacing.space16),
    ) {
        content.dailyQuote?.let { dailyQuote ->
            DailyQuoteCard(
                dailyQuote = dailyQuote,
                onOtherQuoteClick = onOtherQuoteClick,
                onQuoteClick = { onQuoteClick(dailyQuote.quote.id) },
                onShareClick = { onShareClick(dailyQuote.quote.id) },
            )
        }
        RecordTiles(
            content = content,
            onBooksClick = onBooksClick,
            onAllQuotesClick = onAllQuotesClick,
        )
        if (content.recentQuotes.isNotEmpty()) {
            RecentQuotes(
                quotes = content.recentQuotes,
                onQuoteClick = onQuoteClick,
                onAllQuotesClick = onAllQuotesClick,
            )
        }
    }
}

/** 두 칸의 높이를 맞춘다. 글꼴이 크면 칸이 좁아 글이 여러 줄로 쪼개지므로 세로로 둔다. */
@Composable
private fun RecordTiles(
    content: HomeUiState.Content,
    onBooksClick: () -> Unit,
    onAllQuotesClick: () -> Unit,
) {
    val spacing = InklingTheme.spacing
    val finishedTile: @Composable (Modifier) -> Unit = { tileModifier ->
        RecordTile(
            icon = InklingIcons.Books,
            count = stringResource(
                R.string.home_finished_count,
                content.finishedBookCount.toString(),
            ),
            label = stringResource(R.string.home_finished_label),
            onClick = onBooksClick,
            modifier = tileModifier,
        )
    }
    val quoteTile: @Composable (Modifier) -> Unit = { tileModifier ->
        RecordTile(
            icon = InklingIcons.Quote,
            count = stringResource(R.string.collected_quote_count, content.quoteCount.toString()),
            label = stringResource(R.string.collected_quotes),
            onClick = onAllQuotesClick,
            modifier = tileModifier,
        )
    }
    if (isLargeFontScale()) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.space12)) {
            finishedTile(Modifier.fillMaxWidth())
            quoteTile(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            modifier = Modifier.height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(spacing.space12),
        ) {
            val tileModifier = Modifier
                .weight(1f)
                .fillMaxHeight()
            finishedTile(tileModifier)
            quoteTile(tileModifier)
        }
    }
}

@Composable
private fun DailyQuoteCard(
    dailyQuote: DailyQuoteCardState,
    onOtherQuoteClick: () -> Unit,
    onQuoteClick: () -> Unit,
    onShareClick: () -> Unit,
) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    val typography = InklingTheme.typography
    val quote = dailyQuote.quote
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(InklingTheme.shapes.lg)
            .background(colors.bg.brand)
            .darkSurfaceClick(onClick = onQuoteClick)
            .padding(spacing.space20),
        verticalArrangement = Arrangement.spacedBy(spacing.space16),
    ) {
        val dateLabelGroup: @Composable () -> Unit = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.space8),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_daily_quote),
                    modifier = Modifier.snapToLineHeight(typography.labelSm),
                    color = colors.text.inverse,
                    style = typography.labelSm,
                )
                Text(
                    text = dateText(dailyQuote.date),
                    color = colors.text.inverseSecondary,
                    style = typography.captionMd,
                )
            }
        }
        // 누르는 영역은 Compose가 48dp로 넓힌다. 머리 줄 높이는 그대로 둔다.
        val refreshButton: @Composable () -> Unit = {
            Row(
                modifier = Modifier
                    .clip(InklingTheme.shapes.xs)
                    .darkSurfaceClick(onClick = onOtherQuoteClick),
                horizontalArrangement = Arrangement.spacedBy(spacing.space4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(InklingIcons.Refresh),
                    contentDescription = null,
                    modifier = Modifier.size(SmallIconSize),
                    tint = colors.action.disabled,
                )
                Text(
                    text = stringResource(R.string.home_other_quote),
                    modifier = Modifier.snapToLineHeight(typography.labelSm),
                    color = colors.action.disabled,
                    style = typography.labelSm,
                )
            }
        }
        // 글꼴이 크거나 폭이 좁으면 "다른 문장"이 다음 줄로 내려간다.
        // 일반 글꼴에서는 세 요소를 한 줄에서 세로 가운데로 맞춘다.
        if (isLargeFontScale()) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(spacing.space8),
            ) {
                dateLabelGroup()
                refreshButton()
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                dateLabelGroup()
                refreshButton()
            }
        }
        AnimatedContent(
            targetState = quote,
            modifier = Modifier.fillMaxWidth(),
            transitionSpec = { quoteChange() },
            label = "dailyQuote",
            contentKey = HomeQuote::id,
        ) { shownQuote ->
            // 사라지는 문장은 누를 수 없고, 화면 읽기가 새 문장과 함께 읽지 않는다.
            val isLeaving = shownQuote.id != quote.id
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isLeaving) Modifier.clearAndSetSemantics {} else Modifier),
                verticalArrangement = Arrangement.spacedBy(spacing.space16),
            ) {
                UnderlinedQuote(text = shownQuote.text, style = UnderlinedQuoteStyle.OnDark)
                DailyQuoteBook(
                    quote = shownQuote,
                    onShareClick = onShareClick.takeUnless { isLeaving },
                )
            }
        }
    }
}

/** 이전 문장이 다 사라진 뒤에 새 문장이 나타나 글자가 겹쳐 보이지 않는다. 높이는 처음부터 함께 바뀐다. */
private fun AnimatedContentTransitionScope<HomeQuote>.quoteChange(): ContentTransform =
    fadeIn(
        tween(
            durationMillis = InklingMotion.MEDIUM,
            delayMillis = InklingMotion.PRESS,
            easing = InklingMotion.enter,
        ),
    ) togetherWith fadeOut(
        tween(InklingMotion.PRESS, easing = InklingMotion.exit),
    ) using SizeTransform(
        // 글자가 자리 밖으로 조금 나가도 자르지 않는다.
        clip = false,
        sizeAnimationSpec = { _, _ ->
            tween(InklingMotion.MEDIUM, easing = InklingMotion.standard)
        },
    )

@Composable
private fun DailyQuoteBook(quote: HomeQuote, onShareClick: (() -> Unit)?) {
    val spacing = InklingTheme.spacing
    // 글꼴이 크면 공유 버튼 옆에 제목이 들어갈 자리가 없다.
    val isLargeFont = isLargeFontScale()
    Column(verticalArrangement = Arrangement.spacedBy(spacing.space12)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.space12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BookCover(
                title = quote.bookTitle,
                author = quote.author,
                color = quote.coverColor.toInklingCoverColor(),
                image = quote.coverImage,
                size = BookCoverSize.XSmall,
                isOnDarkSurface = true,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = quote.bookTitle,
                    color = InklingTheme.colors.text.inverse,
                    style = InklingTheme.typography.labelMd.breakingAtSpaces(),
                )
                val page = quote.page?.let { pageText(it) }
                val author = quote.author.takeIf { it.isNotBlank() }
                val authorAndPage = if (author != null && page != null) {
                    stringResource(R.string.home_daily_author_page, author, page)
                } else {
                    author ?: page
                }
                if (authorAndPage != null) {
                    Text(
                        text = authorAndPage,
                        color = InklingTheme.colors.text.inverseSecondary,
                        style = InklingTheme.typography.captionMd.breakingAtSpaces(),
                    )
                }
            }
            if (!isLargeFont) SharePill(onShareClick)
        }
        if (isLargeFont) SharePill(onShareClick, Modifier.align(Alignment.End))
    }
}

// 네이비 카드 위의 둥근 버튼은 공통 버튼에 없는 모양이다.
@Composable
private fun SharePill(onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    Row(
        modifier = modifier
            .heightIn(min = SharePillHeight)
            .clip(InklingTheme.shapes.full)
            .background(colors.decoration.underline)
            .then(if (onClick == null) Modifier else Modifier.darkSurfaceClick(onClick = onClick))
            .padding(horizontal = spacing.space16),
        horizontalArrangement = Arrangement.spacedBy(spacing.space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(InklingIcons.Share),
            contentDescription = null,
            modifier = Modifier.size(SmallIconSize),
            tint = colors.text.inverse,
        )
        Text(
            text = stringResource(R.string.home_share),
            color = colors.text.inverse,
            style = InklingTheme.typography.labelSm,
        )
    }
}

@Composable
private fun RecentQuotes(
    quotes: List<HomeQuote>,
    onQuoteClick: (quoteId: String) -> Unit,
    onAllQuotesClick: () -> Unit,
) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    val shape = InklingTheme.shapes.lg
    Column(
        modifier = Modifier.padding(top = spacing.space8),
        verticalArrangement = Arrangement.spacedBy(spacing.space12),
    ) {
        InklingSectionHeader(
            // 제목 글꼴이 줄 높이보다 커 아래 카드가 밀리지 않게 맞춘다.
            modifier = Modifier.snapToLineHeight(InklingTheme.typography.titleSection),
            title = stringResource(R.string.home_recent_title),
            actionText = stringResource(R.string.home_recent_all),
            onActionClick = onAllQuotesClick,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.surface.card)
                .border(LineWidth, colors.border.default, shape)
                .padding(LineWidth),
        ) {
            quotes.forEachIndexed { index, quote ->
                if (index > 0) InklingDivider(Modifier.padding(horizontal = spacing.space16))
                RecentQuoteRow(
                    quote = quote.text,
                    bookTitle = quote.bookTitle,
                    author = quote.author,
                    coverColor = quote.coverColor.toInklingCoverColor(),
                    coverImage = quote.coverImage,
                    date = dateText(quote.savedDate),
                    onClick = { onQuoteClick(quote.id) },
                )
            }
        }
    }
}

/** 빈 상태와 순서 안내를 화면 가운데에 두고, 창이 낮으면 스크롤한다. */
@Composable
private fun HomeEmptyBody(onCaptureClick: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = InklingTheme.spacing
    BoxWithConstraints(modifier) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .inklingContentWidth()
                .heightIn(min = maxHeight)
                .padding(horizontal = spacing.space20)
                .padding(top = spacing.space32, bottom = spacing.space24),
            verticalArrangement = Arrangement.spacedBy(spacing.space40, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            InklingEmptyState(
                icon = InklingIcons.Bookmark,
                title = stringResource(R.string.home_empty_title),
                description = stringResource(R.string.home_empty_description),
                action = InklingButtonAction(
                    text = stringResource(R.string.home_empty_action),
                    onClick = onCaptureClick,
                ),
            )
            CaptureSteps()
        }
    }
}

// 이 화면에만 있는 순서 안내다.
@Composable
private fun CaptureSteps() {
    val steps = listOf(
        R.string.home_empty_step_capture,
        R.string.home_empty_step_pick,
        R.string.home_empty_step_save,
    )
    val spacing = InklingTheme.spacing
    val cardModifier = Modifier
        .fillMaxWidth()
        .background(InklingTheme.colors.surface.tint, InklingTheme.shapes.lg)
        .padding(vertical = spacing.space16)
    // 글꼴이 크면 세 칸에 단어가 들어가지 않아 세로로 쌓는다.
    if (isLargeFontScale()) {
        Column(cardModifier, verticalArrangement = Arrangement.spacedBy(spacing.space12)) {
            steps.forEachIndexed { index, label ->
                CaptureStep(index + 1, stringResource(label), Modifier.fillMaxWidth())
            }
        }
    } else {
        Row(cardModifier) {
            steps.forEachIndexed { index, label ->
                CaptureStep(index + 1, stringResource(label), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CaptureStep(number: Int, label: String, modifier: Modifier = Modifier) {
    val colors = InklingTheme.colors
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space4),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = number.toString(),
            modifier = Modifier.snapToLineHeight(InklingTheme.typography.titleSection),
            color = colors.text.accent,
            style = InklingTheme.typography.titleSection,
        )
        Text(
            text = label,
            modifier = Modifier.snapToLineHeight(InklingTheme.typography.labelSmBold),
            color = colors.text.primary,
            style = InklingTheme.typography.labelSmBold.breakingAtSpaces(),
            textAlign = TextAlign.Center,
        )
    }
}

private val TopBarHeight = 56.dp
private val ProfileTouchSize = 48.dp
private val ProfileCircleSize = 36.dp
private val ProfileIconSize = 20.dp
private val ProfileEndPadding = 14.dp
private val SmallIconSize = 16.dp
private val SharePillHeight = 36.dp
private val LineWidth = 1.dp

@Composable
private fun HomeScreenPreviewContent(uiState: HomeUiState) {
    InklingTheme {
        HomeScreen(uiState, {}, {}, {}, {}, {}, {}, {})
    }
}

private val PreviewQuote = HomeQuote(
    id = "preview",
    text = "새는 알에서 나오려고 투쟁한다.\n알은 세계이다.",
    bookTitle = "데미안",
    author = "헤르만 헤세",
    coverColor = null,
    page = 98,
    savedDate = LocalDate.of(2026, 11, 12),
)

private val PreviewContent = HomeUiState.Content(
    dailyQuote = DailyQuoteCardState(LocalDate.of(2026, 12, 21), PreviewQuote),
    finishedBookCount = 12,
    quoteCount = 48,
    recentQuotes = listOf(
        PreviewQuote.copy(
            id = "preview-1",
            text = "가장 중요한 것은\n눈에 보이지 않아.",
            bookTitle = "어린 왕자",
            savedDate = LocalDate.of(2026, 12, 18),
        ),
        PreviewQuote.copy(
            id = "preview-2",
            text = "그는 오래도록\n창밖을 바라보았다.",
            bookTitle = "어린 왕자",
            savedDate = LocalDate.of(2026, 12, 17),
        ),
    ),
)

@Preview(name = "6-197 오늘의 문장", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun HomeContentPreview() = HomeScreenPreviewContent(PreviewContent)

@Preview(name = "12-1804 문장 없음", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun HomeEmptyPreview() = HomeScreenPreviewContent(HomeUiState.Empty)

@Preview(name = "읽는 중", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun HomeLoadingPreview() = HomeScreenPreviewContent(HomeUiState.Loading)

@Preview(name = "긴 제목, 저자 없음, 카드 숨김", widthDp = 320, heightDp = 640, fontScale = 2f)
@Composable
private fun HomeLongContentPreview() = HomeScreenPreviewContent(
    PreviewContent.copy(
        dailyQuote = DailyQuoteCardState(
            LocalDate.of(2026, 12, 21),
            PreviewQuote.copy(
                bookTitle = LongPreviewTitle,
                author = "",
                coverColor = CoverColor.DEFAULT_MANUAL,
            ),
        ),
    ),
)
