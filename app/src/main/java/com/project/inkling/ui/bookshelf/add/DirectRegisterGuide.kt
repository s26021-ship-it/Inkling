package com.project.inkling.ui.bookshelf.add

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.project.inkling.R
import com.project.inkling.ui.component.InklingButtonSize
import com.project.inkling.ui.component.InklingSecondaryButton
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.snapToLineHeight
import com.project.inkling.ui.theme.InklingTheme

/** 찾는 책이 없을 때 직접 등록으로 안내한다. */
@Composable
internal fun DirectRegisterGuide(onRegisterClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = InklingTheme.colors
    val spacing = InklingTheme.spacing
    val descriptionStyle = InklingTheme.typography.bodySm.breakingAtSpaces()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface.tint, InklingTheme.shapes.md)
            .padding(spacing.space16),
        verticalArrangement = Arrangement.spacedBy(spacing.space16),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.space4)) {
            Text(
                text = stringResource(R.string.book_add_guide_title),
                modifier = Modifier.semantics { heading() },
                color = colors.text.primary,
                style = InklingTheme.typography.labelMd.breakingAtSpaces(),
            )
            Text(
                text = stringResource(R.string.book_add_guide_description),
                modifier = Modifier.snapToLineHeight(descriptionStyle),
                color = colors.text.secondary,
                style = descriptionStyle,
            )
        }
        InklingSecondaryButton(
            text = stringResource(R.string.book_add_register),
            onClick = onRegisterClick,
            modifier = Modifier.fillMaxWidth(),
            size = InklingButtonSize.Medium,
        )
    }
}
