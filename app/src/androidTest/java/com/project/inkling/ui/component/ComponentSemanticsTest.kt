package com.project.inkling.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ComponentSemanticsTest {
    @get:Rule
    val rule = createComposeRule()

    private fun setContent(content: @Composable () -> Unit) = rule.setContent {
        InklingTheme { Box(Modifier.padding(24.dp)) { content() } }
    }

    @Test
    fun smallControls_have48dpTouchHeight() {
        setContent {
            Column {
                InklingPrimaryButton("작은 버튼", onClick = {}, size = InklingButtonSize.Small)
                InklingChip("칩", selected = false, onClick = {})
                InklingTextButton("글자 버튼", onClick = {})
            }
        }

        rule.onNodeWithText("작은 버튼").assertTouchHeightIsEqualTo(48.dp)
        rule.onNodeWithText("칩").assertTouchHeightIsEqualTo(48.dp)
        rule.onNodeWithText("글자 버튼").assertTouchHeightIsEqualTo(48.dp)
    }

    @Test
    fun iconButton_is48dpAndNamed() {
        setContent { InklingIconButton(InklingIcons.Back, "뒤로 가기", onClick = {}) }

        rule.onNodeWithContentDescription("뒤로 가기")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun chip_respondsToTouchOutsideItsVisibleHeight() {
        var clicks = 0
        setContent { InklingChip("칩", selected = false, onClick = { clicks++ }) }

        rule.onNodeWithText("칩").performTouchInput { click(center.copy(y = -4.dp.toPx())) }

        rule.runOnIdle { assertEquals(1, clicks) }
    }

    @Test
    fun disabledButton_isAnnouncedAndIgnoresClick() {
        var clicks = 0
        setContent { InklingPrimaryButton("저장하기", onClick = { clicks++ }, enabled = false) }

        rule.onNodeWithText("저장하기").assertIsNotEnabled().performTouchInput { click() }

        rule.runOnIdle { assertEquals(0, clicks) }
    }

    @Test
    fun segmentedControl_movesSelection() {
        var selected by mutableStateOf(0)
        setContent {
            InklingSegmentedControl(
                options = listOf(
                    InklingOption("사진으로 인식", InklingIcons.Camera),
                    InklingOption("직접 입력", InklingIcons.Pen),
                ),
                selectedIndex = selected,
                onOptionSelected = { selected = it },
            )
        }
        rule.onNodeWithText("사진으로 인식").assertIsSelected()

        rule.onNodeWithText("직접 입력").performClick()

        rule.onNodeWithText("직접 입력").assertIsSelected()
        rule.onNodeWithText("사진으로 인식").assertIsNotSelected()
    }

    @Test
    fun bottomTabs_haveTabRoleAndSelection() {
        var selected by mutableStateOf(InklingTab.Today)
        setContent { InklingBottomTabBar(selected, onTabSelected = { selected = it }) }

        rule.onNodeWithText("책장").assert(hasRole(Role.Tab)).performClick()

        rule.onNodeWithText("책장").assertIsSelected()
        rule.onNodeWithText("오늘").assertIsNotSelected()
    }

    @Test
    fun toggleRow_togglesFromItsLabelAsSwitch() {
        var checked by mutableStateOf(false)
        setContent {
            InklingToggleMenuRow(
                icon = InklingIcons.Bell,
                label = "오늘의 문장 알림",
                checked = checked,
                onCheckedChange = { checked = it },
            )
        }

        rule.onNodeWithText("오늘의 문장 알림")
            .assert(hasRole(Role.Switch))
            .assertIsOff()
            .performClick()
            .assertIsOn()
    }

    @Test
    fun textField_readsLabelHintAndError() {
        var errorMessage by mutableStateOf<String?>(null)
        setContent {
            InklingTextField(
                state = TextFieldState(),
                label = "제목",
                placeholder = "제목을 입력해주세요",
                isOptional = true,
                errorMessage = errorMessage,
            )
        }
        val field = rule.onNode(hasSetTextAction())
        val hint = field.fetchSemanticsNode().config[SemanticsProperties.HintText]
        listOf("제목", "선택", "제목을 입력해주세요").forEach {
            assertTrue("hintText에 '$it'이 있어야 한다: $hint", it in hint)
        }
        field.assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Error))

        rule.runOnIdle { errorMessage = "제목이 비어 있어요" }

        field.assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "제목이 비어 있어요"))
        rule.onNodeWithText("제목이 비어 있어요").assertExists()
    }

    @Test
    fun fieldLabel_isReadOnceWithTextFieldButAloneElsewhere() {
        setContent {
            Column {
                InklingTextField(TextFieldState(), label = "제목", placeholder = "입력해주세요")
                InklingFieldLabel("문장", isOptional = true)
            }
        }

        rule.onNodeWithText("제목").assertDoesNotExist()
        rule.onNodeWithText("문장").assert(hasText("선택"))
    }

    @Test
    fun sectionActionText_withoutHandlerIsNotAButton() {
        setContent { InklingSectionHeader(title = "모은 문장", actionText = "128개") }

        rule.onNodeWithText("128개").assertHasNoClickAction()
    }

    @Test
    fun searchField_clearButtonEmptiesTextAndDisappears() {
        val state = TextFieldState("데미안")
        setContent { InklingSearchField(state, "제목이나 저자") }

        rule.onNodeWithContentDescription("입력한 내용 지우기").performClick()

        rule.runOnIdle { assertEquals("", state.text.toString()) }
        rule.onNodeWithContentDescription("입력한 내용 지우기").assertDoesNotExist()
    }

    private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)
}
