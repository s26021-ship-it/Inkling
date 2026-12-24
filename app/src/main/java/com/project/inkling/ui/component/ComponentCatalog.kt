package com.project.inkling.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme

/** 컴포넌트를 눈으로 확인하는 개발용 목록. 앱 화면에서는 쓰지 않는다. */
@Composable
private fun ComponentCatalog(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space16),
    ) {
        BarCatalog()
        Column(
            modifier = Modifier
                .inklingContentWidth()
                .padding(horizontal = InklingTheme.spacing.space20),
            verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space16),
        ) {
            ButtonCatalog()
            SelectionCatalog()
            FieldCatalog()
            GuideCatalog()
        }
    }
}

@Composable
private fun BarCatalog() {
    InklingLargeTopBar(
        title = "책장",
        trailing = { InklingIconButton(InklingIcons.Plus, "책 추가", onClick = {}) },
    )
    InklingTopBar(
        title = "문장 저장",
        navigationIcon = { InklingIconButton(InklingIcons.Back, "뒤로 가기", onClick = {}) },
        trailing = { InklingTopBarText("다시 찍기", onClick = {}) },
    )
    InklingDarkTopBar(
        title = "밑줄 긋기",
        navigationIcon = {
            InklingIconButton(
                icon = InklingIcons.Back,
                contentDescription = "뒤로 가기",
                onClick = {},
                tint = InklingTheme.colors.text.inverse,
            )
        },
    )
    InklingBottomTabBar(selectedTab = InklingTab.Today, onTabSelected = {})
    InklingBottomActionBar(
        primaryAction = InklingButtonAction("새로 추가하기", onClick = {}),
        secondaryAction = InklingButtonAction("있는 책 보기", onClick = {}),
    )
    Box(Modifier.fillMaxWidth().height(ToastPreviewHeight)) {
        InklingToastHost(
            toast = InklingToastMessage(id = 1, text = "문장을 저장했어요", actionLabel = "보기"),
            onAction = {},
            onDismiss = {},
            contentPadding = PaddingValues(),
        )
    }
}

@Composable
private fun ButtonCatalog() {
    val spacing = InklingTheme.spacing.space8
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalArrangement = Arrangement.spacedBy(spacing),
    ) {
        InklingButtonSize.entries.forEach { size ->
            InklingPrimaryButton("저장하기", onClick = {}, size = size)
            InklingPrimaryButton("저장하기", onClick = {}, size = size, enabled = false)
            InklingSecondaryButton("저장하기", onClick = {}, size = size)
        }
        InklingWhiteButton("시작하기", onClick = {})
        InklingDangerButton("삭제하기", onClick = {})
        InklingTextButton("다른 문장", onClick = {}, icon = InklingIcons.Refresh)
    }
}

@Composable
private fun SelectionCatalog() {
    InklingSegmentedControl(
        options = listOf(
            InklingOption("사진으로 인식", InklingIcons.Camera),
            InklingOption("직접 입력", InklingIcons.Pen),
        ),
        selectedIndex = 0,
        onOptionSelected = {},
    )
    InklingToolButtonGroup(
        options = listOf(
            InklingOption("형광펜", InklingIcons.Pen),
            InklingOption("지우개", InklingIcons.Eraser),
        ),
        selectedIndex = 0,
        onOptionSelected = {},
    )
    InklingChipGroup {
        InklingChip("최근에 읽은 순", selected = true, onClick = {})
        InklingChip("별점 높은 순", selected = false, onClick = {})
        InklingChip("제목 순", selected = false, onClick = {})
    }
}

@Composable
private fun FieldCatalog() {
    val emptyState = remember { TextFieldState() }
    val filledState = remember { TextFieldState("데미안") }
    InklingSearchField(state = filledState, placeholder = "제목이나 저자")
    InklingTextField(
        state = emptyState,
        label = "제목",
        placeholder = "제목을 입력해주세요",
        errorMessage = "제목을 입력해주세요",
    )
    InklingTextArea(
        state = emptyState,
        placeholder = "이 문장을 읽고 떠오른 생각을 남겨보세요",
        style = InklingTextAreaStyle.Quote,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space20)) {
        InklingDateField("시작한 날", "2026.11.02", onClick = {}, Modifier.weight(1f))
        InklingDateField("다 읽은 날", "2026.11.20", onClick = {}, Modifier.weight(1f))
    }
    InklingDateRangeField(
        startDate = "2026.11.02",
        endDate = "2026.11.20",
        onStartDateClick = {},
        onEndDateClick = {},
    )
    InklingFieldLabel(text = "담은 문장", count = 2)
}

@Composable
private fun GuideCatalog() {
    InklingSectionHeader(title = "최근에 모은 문장", actionText = "전체")
    InklingDivider()
    InklingMenuRow(
        icon = InklingIcons.Clock,
        label = "알림 시간",
        onClick = {},
        value = "오전 8:00",
        showsForwardIcon = true,
    )
    InklingToggleMenuRow(
        icon = InklingIcons.Bell,
        label = "오늘의 문장 알림",
        checked = true,
        onCheckedChange = {},
    )
    InklingToggleMenuRow(
        icon = null,
        label = "쪽수 넣기",
        checked = true,
        onCheckedChange = {},
    )
    InklingMenuRow(InklingIcons.Trash, "책 삭제", onClick = {}, isDestructive = true)
    InklingEmptyState(
        icon = InklingIcons.Books,
        title = "아직 담은 책이 없어요",
        description = "읽었거나 읽고 있는 책을 담아보세요.",
        action = InklingButtonAction("첫 책 추가하기", onClick = {}),
    )
}

private val ToastPreviewHeight = 96.dp

@Preview(name = "390", widthDp = 390, heightDp = 2000)
@Preview(name = "320, 글꼴 200%", widthDp = 320, heightDp = 4000, fontScale = 2f)
@Preview(name = "840", widthDp = 840, heightDp = 2000)
@Preview(name = "가로", widthDp = 844, heightDp = 390)
@Composable
private fun ComponentCatalogPreview() {
    InklingTheme {
        Surface(color = InklingTheme.colors.bg.page) {
            ComponentCatalog()
        }
    }
}

@Preview(name = "다이얼로그", widthDp = 390, heightDp = 400)
@Composable
private fun DialogPreview() {
    InklingTheme {
        InklingDialog(
            title = "쓰던 내용을 두고\n나갈까요?",
            description = "지금 나가면 쓴 내용이 저장되지 않아요.",
            confirmAction = InklingButtonAction("계속 쓰기", onClick = {}),
            dismissAction = InklingButtonAction("나가기", onClick = {}),
            onDismissRequest = {},
        )
    }
}

@Preview(name = "삭제 다이얼로그", widthDp = 390, heightDp = 400)
@Composable
private fun DestructiveDialogPreview() {
    InklingTheme {
        InklingDialog(
            title = "『데미안』을 책장에서\n삭제할까요?",
            description = "모은 문장 3개와 감상도 함께 삭제돼요.\n되돌릴 수 없어요.",
            confirmAction = InklingButtonAction("삭제하기", onClick = {}),
            dismissAction = InklingButtonAction("취소", onClick = {}),
            onDismissRequest = {},
            isDestructive = true,
        )
    }
}

@Preview(name = "버튼 눌림", widthDp = 390)
@Composable
private fun PressedButtonsPreview() {
    PreviewPage {
        PreviewInteraction(PressInteraction.Press(Offset.Zero)) { ButtonStates() }
    }
}

@Preview(name = "버튼 꺼짐", widthDp = 390)
@Composable
private fun DisabledButtonsPreview() {
    PreviewPage {
        StateRow {
            InklingButtonSize.entries.forEach { size ->
                InklingPrimaryButton("저장하기", onClick = {}, size = size, enabled = false)
                InklingSecondaryButton("저장하기", onClick = {}, size = size, enabled = false)
            }
            InklingDangerButton("삭제하기", onClick = {}, enabled = false)
            InklingTintButton("추가", onClick = {}, enabled = false)
        }
    }
}

@Preview(name = "토글과 탭", widthDp = 390)
@Composable
private fun SelectionStatesPreview() {
    PreviewPage {
        listOf(true, false).forEach { checked ->
            listOf(true, false).forEach { enabled ->
                InklingToggleMenuRow(
                    icon = InklingIcons.Bell,
                    label = "오늘의 문장 알림",
                    checked = checked,
                    onCheckedChange = {},
                    enabled = enabled,
                )
            }
        }
        InklingTab.entries.forEach { tab ->
            InklingBottomTabBar(selectedTab = tab, onTabSelected = {})
        }
    }
}

@Preview(name = "입력 칸 빈 값", widthDp = 390)
@Composable
private fun EmptyFieldsPreview() {
    PreviewPage {
        InklingSearchField(state = remember { TextFieldState() }, placeholder = "제목이나 저자")
        FieldStates(text = "")
    }
}

@Preview(name = "입력 칸 채움", widthDp = 390)
@Composable
private fun FilledFieldsPreview() {
    PreviewPage {
        InklingSearchField(
            state = remember { TextFieldState("데미안") },
            placeholder = "제목이나 저자",
        )
        FieldStates(text = "새는 알에서 나오려고 투쟁한다.")
    }
}

@Preview(name = "입력 칸 포커스", widthDp = 390)
@Composable
private fun FocusedFieldsPreview() {
    PreviewPage {
        PreviewInteraction(FocusInteraction.Focus()) { FieldStates(text = "") }
    }
}

@Composable
private fun ButtonStates() {
    StateRow {
        InklingButtonSize.entries.forEach { size ->
            InklingPrimaryButton("저장하기", onClick = {}, size = size)
            InklingSecondaryButton("저장하기", onClick = {}, size = size)
        }
        InklingDangerButton("삭제하기", onClick = {})
        InklingTintButton("추가", onClick = {})
    }
    // 흰색 버튼은 네이비 배경 위에서만 쓴다.
    Box(
        Modifier
            .background(InklingTheme.colors.action.primary)
            .padding(InklingTheme.spacing.space16),
    ) {
        InklingWhiteButton("시작하기", onClick = {})
    }
}

@Composable
private fun FieldStates(text: String) {
    InklingTextField(
        state = remember { TextFieldState(text) },
        label = "제목",
        placeholder = "제목을 입력해주세요",
        isOptional = true,
        showsClearButton = true,
    )
    InklingTextAreaStyle.entries.forEach { style ->
        InklingTextArea(
            state = remember { TextFieldState(text) },
            placeholder = "이 문장을 읽고 떠오른 생각을 남겨보세요",
            style = style,
        )
    }
}

@Composable
private fun StateRow(content: @Composable () -> Unit) {
    val spacing = InklingTheme.spacing.space8
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalArrangement = Arrangement.spacedBy(spacing),
    ) {
        content()
    }
}

@Composable
internal fun PreviewInteraction(interaction: Interaction, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPreviewInteraction provides interaction, content = content)
}

/** 컴포넌트 목록 Preview들이 함께 쓰는 흰 바탕. */
@Composable
internal fun PreviewPage(content: @Composable () -> Unit) {
    InklingTheme {
        Surface(color = InklingTheme.colors.bg.page) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(InklingTheme.spacing.space20),
                verticalArrangement = Arrangement.spacedBy(InklingTheme.spacing.space16),
            ) {
                content()
            }
        }
    }
}
