package com.project.inkling.ui.component

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import com.project.inkling.ui.theme.InklingTheme
import java.util.Locale

/** 기기와 상관없이 [width]와 [fontScale]로 그린다. 밀도가 정수여야 높이를 더할 때 오차가 쌓이지 않는다. */
@Composable
internal fun SizedContent(
    width: Dp,
    fontScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = fontScale)) {
        InklingTheme {
            Box(
                Modifier
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .requiredWidth(width),
            ) {
                content()
            }
        }
    }
}

internal fun SemanticsNodeInteraction.textLayout(): TextLayoutResult {
    val layouts = mutableListOf<TextLayoutResult>()
    performSemanticsAction(SemanticsActions.GetTextLayoutResult) { getLayout ->
        check(getLayout(layouts))
    }
    return layouts.single()
}

/** 화면에 나뉘어 보이는 줄. 줄바꿈을 조절하려고 넣은 보이지 않는 글자는 뺀다. */
internal fun SemanticsNodeInteraction.visibleLines(): List<String> = textLayout().let { layout ->
    (0 until layout.lineCount).map { line ->
        layout.layoutInput.text
            .substring(layout.getLineStart(line), layout.getLineEnd(line))
            .replace(ZERO_WIDTH_SPACE, "")
            .replace('\u00A0', ' ')
            .trim()
    }
}

/** 말줄임도 넘침도 없이 글이 다 보이는지. 한 단어가 폭보다 넓어 잘린 경우도 찾는다. */
internal fun SemanticsNodeInteraction.showsWholeText(): Boolean = textLayout().let { layout ->
    !layout.didOverflowHeight && (0 until layout.lineCount).all { line ->
        !layout.isLineEllipsized(line) &&
            layout.getLineRight(line) - layout.getLineLeft(line) <= layout.size.width + 1
    }
}

/** 숫자를 현지 숫자로 바꾸는 기기 언어(아랍어)로 그린다. */
@Composable
internal fun ArabicDigitsContent(content: @Composable () -> Unit) {
    val configuration = Configuration(LocalConfiguration.current).apply {
        setLocale(Locale.forLanguageTag("ar-EG-u-nu-arab"))
    }
    CompositionLocalProvider(
        LocalConfiguration provides configuration,
        LocalContext provides LocalContext.current.createConfigurationContext(configuration),
        content = content,
    )
}
