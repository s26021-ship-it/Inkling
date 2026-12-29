package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingTheme

/**
 * 뒤로 가기나 닫기가 있는 화면의 상단바.
 *
 * [title]이 비어 있으면 제목 자리만 비운다(책 상세, 문장 상세).
 * [trailing]에는 [InklingIconButton]이나 [InklingTopBarText]를 넣는다.
 */
@Composable
fun InklingTopBar(
    title: String,
    navigationIcon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier
            .topBarContainer(InklingTheme.colors.bg.page)
            .padding(horizontal = TopBarEdgePadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        navigationIcon()
        // 오른쪽 영역을 먼저 재고 남은 폭을 제목이 쓴다.
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = TopBarTitleGap),
        ) {
            if (title.isNotEmpty()) {
                Text(
                    text = title,
                    modifier = Modifier.semantics { heading() },
                    color = InklingTheme.colors.text.primary,
                    style = InklingTheme.typography.titleSection.breakingAtSpaces(),
                    maxLines = TOP_BAR_TITLE_MAX_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing()
    }
}

/** 탭 첫 화면의 큰 제목 상단바. [trailing]의 글자는 제목 첫 줄과 기준선을 맞춘다. */
@Composable
fun InklingLargeTopBar(
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    InklingLargeTopBar(
        title = AnnotatedString(title),
        modifier = modifier,
        trailing = trailing,
    )
}

/**
 * [InklingLargeTopBar]의 제목을 여러 스타일의 글로 줄 때 쓴다. 한 문단이므로 제목 뒤에 붙인 글은 제목과
 * 기준선을 같이 쓴다.
 */
@Composable
fun InklingLargeTopBar(
    title: AnnotatedString,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    val spacing = InklingTheme.spacing
    val titleStyle = InklingTheme.typography.titleScreen
    Layout(
        contents = listOf(
            {
                Text(
                    text = title,
                    modifier = Modifier.semantics { heading() },
                    color = InklingTheme.colors.text.primary,
                    style = titleStyle.breakingAtSpaces(),
                    maxLines = TOP_BAR_TITLE_MAX_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            trailing,
        ),
        modifier = modifier
            .topBarContainer(InklingTheme.colors.bg.page)
            .padding(start = spacing.space20, end = TopBarEdgePadding),
    ) { (titleMeasurables, trailingMeasurables), constraints ->
        val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val trailingPlaceable = trailingMeasurables.firstOrNull()?.measure(looseConstraints)
        val trailingWidth = trailingPlaceable?.width ?: 0
        val titlePlaceable = titleMeasurables.single().measure(
            looseConstraints.copy(maxWidth = (constraints.maxWidth - trailingWidth).coerceAtLeast(0)),
        )
        val titleTop = spacing.space8.roundToPx()
        val titleBaseline = titleTop + titlePlaceable[FirstBaseline]
        val trailingBaseline = trailingPlaceable?.get(FirstBaseline)
        val trailingTop = when {
            trailingPlaceable == null -> 0
            trailingBaseline != null && trailingBaseline != AlignmentLine.Unspecified ->
                titleBaseline - trailingBaseline
            // 아이콘은 기준선이 없어 제목 첫 줄의 가운데에 맞춘다.
            else -> titleTop + (titleStyle.lineHeight.roundToPx() - trailingPlaceable.height) / 2
        }.coerceAtLeast(0)
        val height = maxOf(
            constraints.minHeight,
            titleTop + titlePlaceable.height,
            trailingTop + (trailingPlaceable?.height ?: 0),
        )
        layout(constraints.maxWidth, height) {
            titlePlaceable.placeRelative(0, titleTop)
            trailingPlaceable?.placeRelative(constraints.maxWidth - trailingWidth, trailingTop)
        }
    }
}

/**
 * 촬영 화면의 어두운 상단바. 제목은 양옆 아이콘 폭과 관계없이 화면 가운데에 둔다.
 *
 * 이 바를 쓰는 화면은 상태바 아이콘을 밝게 바꿔야 한다. 그대로 두면 어두운 아이콘이 배경에 묻힌다.
 */
@Composable
fun InklingDarkTopBar(
    title: String,
    navigationIcon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    Layout(
        contents = listOf(
            navigationIcon,
            {
                Text(
                    text = title,
                    modifier = Modifier.semantics { heading() },
                    color = InklingTheme.colors.text.inverse,
                    style = InklingTheme.typography.titleSection.breakingAtSpaces(),
                    textAlign = TextAlign.Center,
                    maxLines = TOP_BAR_TITLE_MAX_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            trailing,
        ),
        modifier = modifier
            .topBarContainer(InklingTheme.colors.bg.camera)
            .padding(horizontal = TopBarEdgePadding),
    ) { (navigationMeasurables, titleMeasurables, trailingMeasurables), constraints ->
        val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val navigationPlaceable = navigationMeasurables.firstOrNull()?.measure(looseConstraints)
        val trailingPlaceable = trailingMeasurables.firstOrNull()?.measure(looseConstraints)
        // 넓은 쪽만큼 양옆을 똑같이 비워야 제목이 가운데에 있으면서 겹치지 않는다.
        val sideWidth = maxOf(navigationPlaceable?.width ?: 0, trailingPlaceable?.width ?: 0) +
            TopBarTitleGap.roundToPx()
        val titlePlaceable = titleMeasurables.single().measure(
            looseConstraints.copy(maxWidth = (constraints.maxWidth - 2 * sideWidth).coerceAtLeast(0)),
        )
        val height = maxOf(
            constraints.minHeight,
            titlePlaceable.height,
            maxOf(navigationPlaceable?.height ?: 0, trailingPlaceable?.height ?: 0),
        )
        layout(constraints.maxWidth, height) {
            navigationPlaceable?.placeRelative(0, (height - navigationPlaceable.height) / 2)
            titlePlaceable.placeRelative(
                x = (constraints.maxWidth - titlePlaceable.width) / 2,
                y = (height - titlePlaceable.height) / 2,
            )
            trailingPlaceable?.placeRelative(
                x = constraints.maxWidth - trailingPlaceable.width,
                y = (height - trailingPlaceable.height) / 2,
            )
        }
    }
}

/** 상단바 오른쪽 글자. [onClick]이 없으면 누를 수 없는 안내 글이다. */
@Composable
fun InklingTopBarText(
    text: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            // Figma의 바깥 여백은 8dp다. 상단바의 6dp에 2dp를 더해 맞춘다.
            .padding(end = TopBarTitleGap)
            .optionalClick(InklingTheme.shapes.sm, onClick)
            .heightIn(min = TopBarTextHeight)
            .padding(horizontal = InklingTheme.spacing.space12),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = InklingTheme.colors.text.secondary,
            style = InklingTheme.typography.labelSm,
            maxLines = 1,
        )
    }
}

/** 배경은 상태바와 화면 끝까지 채우고, 내용은 시스템 영역과 최대 폭 안에 둔다. */
@Composable
private fun Modifier.topBarContainer(backgroundColor: Color): Modifier = this
    .background(backgroundColor)
    .windowInsetsPadding(
        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    )
    .inklingContentWidth()
    .heightIn(min = TopBarHeight)

private const val TOP_BAR_TITLE_MAX_LINES = 2
private val TopBarHeight = 56.dp
private val TopBarTextHeight = 44.dp

// Figma는 바깥 8dp + 아이콘 영역 44dp + 간격 4dp다. 아이콘 영역을 48dp로 넓힌 만큼 양쪽에서 2dp씩 뺀다.
private val TopBarEdgePadding = 6.dp
private val TopBarTitleGap = 2.dp
