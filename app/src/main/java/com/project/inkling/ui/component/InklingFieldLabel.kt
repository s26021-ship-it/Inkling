package com.project.inkling.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import com.project.inkling.R
import com.project.inkling.ui.theme.InklingTheme

/** 긴 글 입력, 책 선택, 날짜 칸 위에 두는 필드 제목. [InklingTextField]에는 이미 들어 있다. [count]는 담은 개수다. */
@Composable
fun InklingFieldLabel(
    text: String,
    modifier: Modifier = Modifier,
    isOptional: Boolean = false,
    count: Int? = null,
) {
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = InklingTheme.colors.text.primary,
            style = InklingTheme.typography.labelMd.breakingAtSpaces(),
        )
        if (count != null) {
            Text(
                text = count.toString(),
                color = InklingTheme.colors.text.accent,
                style = InklingTheme.typography.labelMd,
            )
        }
        if (isOptional) {
            Text(
                text = stringResource(R.string.field_optional),
                color = InklingTheme.colors.text.secondary,
                style = InklingTheme.typography.captionMd,
            )
        }
    }
}
