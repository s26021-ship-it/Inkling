package com.project.inkling.ui.start

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.node.Ref
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.capture.LightSystemBarIconsEffect
import com.project.inkling.ui.component.InklingToastHost
import com.project.inkling.ui.component.InklingToastMessage
import com.project.inkling.ui.component.InklingWhiteButton
import com.project.inkling.ui.component.LargeFontPreview
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.inklingContentWidth
import com.project.inkling.ui.component.snapToLineHeight
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme
import kotlin.math.roundToInt

/** 처음 한 번만 보이는 시작하기 화면(7-363). */
@Composable
fun StartScreen(
    preparingToastId: Long?,
    onStartClick: () -> Unit,
    onTermsClick: () -> Unit,
    onPrivacyPolicyClick: () -> Unit,
    onToastDismiss: (toastId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    LightSystemBarIconsEffect()
    val spacing = InklingTheme.spacing
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(InklingTheme.colors.bg.brand),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            val windowHeight = maxHeight
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = windowHeight)
                    .inklingContentWidth()
                    .padding(horizontal = spacing.space20),
                // 빈 첫 칸을 두어 소개가 남는 높이의 가운데에 온다.
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier)
                StartIntroduction()
                // 약관 문장 위아래 여백은 링크의 누르는 영역에 쓰도록 AgreementNotice가 맡는다.
                Column {
                    InklingWhiteButton(
                        text = stringResource(R.string.start_action),
                        onClick = onStartClick,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    AgreementNotice(onTermsClick, onPrivacyPolicyClick)
                }
            }
        }
        InklingToastHost(
            toast = preparingToastId?.let {
                InklingToastMessage(it, stringResource(R.string.settings_preparing))
            },
            onAction = {},
            onDismiss = { onToastDismiss(it.id) },
            contentPadding = WindowInsets.safeDrawing.asPaddingValues(),
        )
    }
}

@Composable
private fun StartIntroduction() {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    val typography = InklingTheme.typography
    Column(
        modifier = Modifier.padding(vertical = spacing.space16),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(width = LogoFrameWidth, height = LogoFrameHeight),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(InklingIcons.Logo),
                contentDescription = null,
                modifier = Modifier.size(LogoSize),
                tint = colors.text.inverse,
            )
        }
        Spacer(Modifier.height(spacing.space40))
        Text(
            text = stringResource(R.string.app_name),
            modifier = Modifier.snapToLineHeight(typography.logoXl),
            color = colors.text.inverse,
            style = typography.logoXl,
        )
        Spacer(Modifier.height(spacing.space8))
        Text(
            text = stringResource(R.string.start_tagline),
            color = colors.text.inverse,
            style = typography.bodyMd.breakingAtSpaces(),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(spacing.space16))
        Text(
            text = stringResource(R.string.start_description),
            color = colors.text.inverseSecondary,
            style = typography.bodySm.breakingAtSpaces(),
            textAlign = TextAlign.Center,
        )
    }
}

// 글자 속 링크는 누르는 높이가 한 줄뿐이라, 글자 위에 48dp 이상의 누르는 영역을 따로 겹친다.
@Composable
private fun AgreementNotice(onTermsClick: () -> Unit, onPrivacyPolicyClick: () -> Unit) {
    val terms = stringResource(R.string.start_agreement_terms)
    val privacyName = stringResource(R.string.start_agreement_privacy)
    // 이름이 두 줄로 갈리면 누르는 영역이 글자를 벗어나므로 띄어쓰기에서 줄을 바꾸지 않는다.
    val privacy = privacyName.replace(' ', NoBreakSpace)
    val sentence = stringResource(R.string.start_agreement, terms, privacy)
    val links = listOf(terms to onTermsClick, privacyName to onPrivacyPolicyClick)
    val termsStart = sentence.indexOf(terms)
    val ranges = listOf(
        termsStart until termsStart + terms.length,
        sentence.indexOf(privacy, termsStart + terms.length).let { it until it + privacy.length },
    )
    val text = buildAnnotatedString {
        append(sentence)
        ranges.forEach {
            addStyle(SpanStyle(textDecoration = TextDecoration.Underline), it.first, it.last + 1)
        }
    }
    val spacing = InklingTheme.spacing
    val textLayout = remember { Ref<TextLayoutResult>() }
    Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
            Text(
                text = text,
                color = InklingTheme.colors.text.inverseSecondary,
                style = InklingTheme.typography.captionMd.breakingAtSpaces(),
                textAlign = TextAlign.Center,
                onTextLayout = { textLayout.value = it },
            )
            links.forEach { (name, onClick) ->
                Box(
                    Modifier
                        .clickable(role = Role.Button, onClick = onClick)
                        .semantics { contentDescription = name },
                )
            }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val textPlaceable = measurables.first().measure(
            Constraints(minWidth = width, maxWidth = width),
        )
        val layout = checkNotNull(textLayout.value)
        val minTarget = MinTouchTarget.roundToPx()
        val lines = ranges.map { layout.getLineForOffset(it.first) }
        val sizes = ranges.mapIndexed { index, range ->
            val bounds = layout.getPathForRange(range.first, range.last + 1).getBounds()
            val lineHeight = layout.getLineBottom(lines[index]) - layout.getLineTop(lines[index])
            IntSize(
                width = bounds.width.roundToInt().coerceAtLeast(minTarget).coerceAtMost(width),
                height = lineHeight.roundToInt().coerceAtLeast(minTarget),
            ) to bounds.center.x.roundToInt()
        }
        // 두 링크가 다른 줄에 있으면 두 줄 사이에서 영역을 나눠, 글자가 자기 링크의 영역에 있게 한다.
        val isSplit = lines.first() != lines.last()
        val boundary = (layout.getLineBottom(lines.first()) + layout.getLineTop(lines.last())) / 2
        // 윗줄의 영역이 버튼을 가리지 않도록 필요한 만큼 글자를 내린다.
        val textTop = maxOf(
            spacing.space12.roundToPx(),
            if (isSplit) sizes.first().first.height - boundary.roundToInt() else 0,
        )
        var height = maxOf(textTop + textPlaceable.height + spacing.space16.roundToPx(), minTarget)
        val targets = sizes.mapIndexed { index, (size, centerX) ->
            val top = if (isSplit) {
                val edge = textTop + boundary.roundToInt()
                if (index == 0) edge - size.height else edge
            } else {
                val lineCenter =
                    (layout.getLineTop(lines[index]) + layout.getLineBottom(lines[index])) / 2
                (textTop + lineCenter.roundToInt() - size.height / 2).coerceAtLeast(0)
            }
            height = maxOf(height, top + size.height)
            IntRect(IntOffset((centerX - size.width / 2).coerceIn(0, width - size.width), top), size)
        }
        val targetPlaceables = measurables.drop(1).zip(targets) { measurable, target ->
            measurable.measure(Constraints.fixed(target.width, target.height)) to target
        }
        layout(width, height) {
            textPlaceable.place(0, textTop)
            targetPlaceables.forEach { (placeable, target) -> placeable.place(target.topLeft) }
        }
    }
}

private val MinTouchTarget = 48.dp
private const val NoBreakSpace = '\u00A0'

// Figma의 로고 자리는 93.6x108이고 그 안의 그림은 ic_logo(73 정사각형)를 1.2배 한 크기다.
private val LogoFrameWidth = 93.6.dp
private val LogoFrameHeight = 108.dp
private val LogoSize = 87.6.dp

@Preview(name = "7-363 시작하기", widthDp = 390, heightDp = 844)
@Preview(name = "7-363 글꼴 200%", widthDp = 390, heightDp = 844, fontScale = 2f)
@Preview(name = "7-363 320dp", widthDp = 320, heightDp = 640)
@Preview(name = "7-363 가로", widthDp = 844, heightDp = 390)
@Composable
private fun StartScreenPreview() {
    InklingTheme {
        StartScreen(null, {}, {}, {}, {})
    }
}

@Preview(name = "7-363 약관 준비 중", widthDp = 390, heightDp = 844)
@LargeFontPreview
@Composable
private fun StartScreenToastPreview() {
    InklingTheme {
        StartScreen(1L, {}, {}, {}, {})
    }
}
