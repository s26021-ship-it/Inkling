package com.project.inkling.ui.capture

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.project.inkling.R
import com.project.inkling.ui.component.InklingOption
import com.project.inkling.ui.component.InklingToolButtonGroup
import com.project.inkling.ui.component.breakingAtSpaces
import com.project.inkling.ui.component.inklingContentWidth
import com.project.inkling.ui.component.isLargeFontScale
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/** 형광펜·지우개와 되돌리기. 좁거나 글자가 크면 되돌리기를 아래 줄로 내린다. */
@Composable
internal fun UnderlineToolRow(
    tool: UnderlineTool,
    canUndo: Boolean,
    onToolSelected: (UnderlineTool) -> Unit,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = InklingTheme.spacing
    val options = listOf(
        InklingOption(stringResource(R.string.capture_tool_pen), InklingIcons.Pen),
        InklingOption(stringResource(R.string.capture_tool_eraser), InklingIcons.Eraser),
    )
    val toolGroup: @Composable (Modifier) -> Unit = { groupModifier ->
        InklingToolButtonGroup(
            options = options,
            selectedIndex = tool.ordinal,
            onOptionSelected = { onToolSelected(UnderlineTool.entries[it]) },
            modifier = groupModifier,
        )
    }
    BoxWithConstraints(
        modifier = modifier
            .inklingContentWidth()
            .padding(start = spacing.space20, top = spacing.space12, end = spacing.space20),
    ) {
        // 글꼴을 키우면 한 줄에 필요한 폭도 늘어 "형광펜"이 낱말 중간에서 끊긴다.
        val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        if (maxWidth < StackedToolMaxWidth * fontScale || isLargeFontScale()) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.space8)) {
                toolGroup(Modifier)
                UndoButton(canUndo, onUndo, Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.space12)) {
                toolGroup(Modifier.weight(1f))
                UndoButton(canUndo, onUndo)
            }
        }
    }
}

@Composable
private fun UndoButton(enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = InklingTheme.colors
    val shape = InklingTheme.shapes.md
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .clip(shape)
            .background(colors.surface.card)
            .border(UndoBorderWidth, colors.border.default, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .widthIn(min = UndoButtonWidth)
            .heightIn(min = UndoButtonHeight)
            .padding(horizontal = InklingTheme.spacing.space12),
        horizontalArrangement = Arrangement.spacedBy(
            space = InklingTheme.spacing.space8,
            alignment = Alignment.CenterHorizontally,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(InklingIcons.Undo),
            contentDescription = null,
            modifier = Modifier.size(UndoIconSize),
            tint = colors.text.secondary,
        )
        Text(
            text = stringResource(R.string.capture_undo),
            color = colors.text.secondary,
            style = InklingTheme.typography.labelSm.breakingAtSpaces(),
        )
    }
}

private const val DISABLED_ALPHA = 0.4f
private val StackedToolMaxWidth = 280.dp
private val UndoButtonWidth = 108.dp
private val UndoButtonHeight = 52.dp
private val UndoBorderWidth = 1.dp
private val UndoIconSize = 20.dp
