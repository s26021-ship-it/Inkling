package com.project.inkling.ui.theme

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

@Preview(name = "글꼴 배율 1.0", showBackground = true)
@Preview(name = "글꼴 배율 2.0", showBackground = true, fontScale = 2f)
@Composable
private fun InklingTypographyPreview() {
    val samples = with(inklingTypography) {
        listOf(
            "Inkling" to logoXl,
            "Inkling" to logoMd,
            "Inkling" to logoSm,
            "quote/hero 마음에 남은 문장" to quoteHero,
            "quote/detail 마음에 남은 문장" to quoteDetail,
            "quote/hero-long 마음에 남은 문장" to quoteHeroLong,
            "quote/list 마음에 남은 문장" to quoteList,
            "quote/page 마음에 남은 문장" to quotePage,
            "title/screen 책장" to titleScreen,
            "title/section 최근 기록" to titleSection,
            "cover/title 책 제목" to coverTitle,
            "cover/title-sm 책 제목" to coverTitleSm,
            "body/md 본문 Body 123" to bodyMd,
            "body/sm 본문 Body 123" to bodySm,
            "label/lg 저장하기" to labelLg,
            "label/md 저장하기" to labelMd,
            "label/sm 저장하기" to labelSm,
            "label/sm-bold 저장하기" to labelSmBold,
            "caption/md 설명 문구" to captionMd,
            "caption/sm 설명 문구" to captionSm,
            "tab/default 홈" to tabDefault,
            "tab/selected 홈" to tabSelected,
            "1,234" to numberLg,
            "4.5" to numberRating,
            "128" to numberMd,
        )
    }

    InklingTheme(dynamicColor = false) {
        Column(modifier = Modifier.padding(16.dp)) {
            samples.forEach { (sample, textStyle) ->
                Text(text = sample, style = textStyle)
            }
        }
    }
}
