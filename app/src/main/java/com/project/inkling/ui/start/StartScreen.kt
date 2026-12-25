package com.project.inkling.ui.start

import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.capture.LightSystemBarIconsEffect
import com.project.inkling.ui.component.InklingToastHost
import com.project.inkling.ui.component.InklingToastMessage
import com.project.inkling.ui.component.InklingWhiteButton
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.inklingContentWidth
import com.project.inkling.ui.component.snapToLineHeight
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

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
                Column(
                    modifier = Modifier.padding(bottom = spacing.space16),
                    verticalArrangement = Arrangement.spacedBy(spacing.space12),
                ) {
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

@Composable
private fun AgreementNotice(onTermsClick: () -> Unit, onPrivacyPolicyClick: () -> Unit) {
    val terms = stringResource(R.string.start_agreement_terms)
    val privacy = stringResource(R.string.start_agreement_privacy)
    val sentence = stringResource(R.string.start_agreement, terms, privacy)
    val linkStyles = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline))
    val links = listOf(terms to onTermsClick, privacy to onPrivacyPolicyClick)
    val text = buildAnnotatedString {
        var written = 0
        links.forEach { (name, onClick) ->
            val start = sentence.indexOf(name, written)
            append(sentence.substring(written, start))
            withLink(LinkAnnotation.Clickable(name, linkStyles) { onClick() }) { append(name) }
            written = start + name.length
        }
        append(sentence.substring(written))
    }
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth(),
        color = InklingTheme.colors.text.inverseSecondary,
        style = InklingTheme.typography.captionMd.breakingAtSpaces(),
        textAlign = TextAlign.Center,
    )
}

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
@Composable
private fun StartScreenToastPreview() {
    InklingTheme {
        StartScreen(1L, {}, {}, {}, {})
    }
}
