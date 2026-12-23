package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingTheme

/** 정렬·거르기 탭 하나. 보이는 높이는 36dp이고 누르는 영역은 48dp다. [InklingChipGroup] 안에 둔다. */
@Composable
fun InklingChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = InklingTheme.colors
    val typography = InklingTheme.typography
    val contentColor = if (selected) colors.text.inverse else colors.text.secondary
    Box(
        modifier = modifier
            .heightIn(min = ChipHeight)
            .clip(InklingTheme.shapes.full)
            .background(if (selected) colors.action.primary else colors.surface.tint)
            .selectable(
                selected = selected,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = contentColor),
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = InklingTheme.spacing.space12),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = contentColor,
            style = if (selected) typography.labelSmBold else typography.bodySm,
            maxLines = 1,
        )
    }
}

/** 하나만 고르는 [InklingChip] 줄. 높이는 44dp이고 폭이 모자라면 옆으로 스크롤한다. */
@Composable
fun InklingChipGroup(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    chips: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .heightIn(min = ChipGroupHeight)
            .horizontalScroll(rememberScrollState())
            .padding(contentPadding)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        chips()
    }
}

private val ChipHeight = 36.dp
private val ChipGroupHeight = 44.dp
