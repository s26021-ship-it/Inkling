package com.project.inkling.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.WindowSize
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import com.project.inkling.ui.theme.InklingIcons
import com.project.inkling.ui.theme.InklingTheme
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ComponentLayoutTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun actionBar_at390dp_matchesFigma() {
        setActionBar(DpSize(390.dp, 844.dp))

        val cancel = bounds("취소")
        val save = bounds("저장하기")
        assertNear(20.dp, cancel.left)
        assertNear(20.dp, screen().right - save.right)
        assertNear(8.dp, save.left - cancel.right)
        assertNear(56.dp, save.height)
    }

    @Test
    fun actionBar_stacksPrimaryOnTopWhenLabelsDoNotFit() {
        setActionBar(
            size = DpSize(320.dp, 844.dp),
            fontScale = 2f,
            primary = "새로 추가하기",
            secondary = "있는 책 보기",
        )

        val primary = bounds("새로 추가하기")
        val secondary = bounds("있는 책 보기")
        assertTrue("$primary, $secondary", primary.bottom < secondary.top)
        assertNear(primary.width, secondary.width)
        assertWholeTextVisible("새로 추가하기")
    }

    @Test
    fun actionBar_onWideWindow_isCenteredWithMaxWidth() {
        setActionBar(DpSize(840.dp, 900.dp))

        assertNear((840.dp - InklingContentMaxWidth) / 2 + 20.dp, bounds("취소").left)
        assertNear((840.dp + InklingContentMaxWidth) / 2 - 20.dp, bounds("저장하기").right)
    }

    @Test
    fun actionBar_followsKeyboardOnTallWindow() {
        setActionBar(DpSize(390.dp, 844.dp), insets = SystemAreas(ime = 300))
        assertNear(300.dp + 12.dp, screen().bottom - bounds("저장하기").bottom)
    }

    @Test
    fun actionBar_staysBehindKeyboardOnShortWindow() {
        setActionBar(DpSize(640.dp, 360.dp), insets = SystemAreas(ime = 200))
        assertNear(12.dp, screen().bottom - bounds("저장하기").bottom)
    }

    @Test
    fun bars_avoidSideCutoutAndNavigationBar() {
        val insets = SystemAreas(cutoutLeft = 200, navigationRight = 200)
        setContent(DpSize(640.dp, 400.dp), insets = insets) {
            Box(Modifier.fillMaxSize()) {
                InklingTopBar(
                    title = "문장 저장",
                    navigationIcon = { InklingIconButton(InklingIcons.Back, "뒤로 가기", {}) },
                    trailing = { InklingTopBarText("다시 찍기") },
                )
                InklingBottomTabBar(
                    selectedTab = InklingTab.Today,
                    onTabSelected = {},
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }

        val back = rule.onNodeWithContentDescription("뒤로 가기").getUnclippedBoundsInRoot()
        assertTrue(back.left >= 200.dp)
        assertTrue(bounds("다시 찍기").right <= 440.dp)
        assertTrue(bounds("오늘").left >= 200.dp)
        assertTrue(bounds("책장").right <= 440.dp)
    }

    @Test
    fun tabBar_sitsAboveNavigationBar() {
        setContent(DpSize(390.dp, 844.dp), insets = SystemAreas(navigationBottom = 48)) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                InklingBottomTabBar(selectedTab = InklingTab.Today, onTabSelected = {})
            }
        }

        assertNear(48.dp, screen().bottom - bounds("오늘").bottom)
    }

    @Test
    fun segmentedControl_atNarrowWidthAndLargeFont_keepsWholeLabels() {
        setContent(DpSize(280.dp, 400.dp), fontScale = 2f) {
            InklingSegmentedControl(
                options = listOf(
                    InklingOption("사진으로 인식", InklingIcons.Camera),
                    InklingOption("직접 입력", InklingIcons.Pen),
                ),
                selectedIndex = 0,
                onOptionSelected = {},
            )
        }

        assertWholeTextVisible("사진으로 인식")
        assertWholeTextVisible("직접 입력")
        assertNear(bounds("사진으로 인식").height, bounds("직접 입력").height)
    }

    @Test
    fun menuRow_movesValueBelowLabelWhenItDoesNotFit() {
        setContent(DpSize(280.dp, 400.dp), fontScale = 2f) {
            InklingMenuRow(
                icon = InklingIcons.Clock,
                label = "알림 시간",
                onClick = {},
                value = "오전 8:00",
                showsForwardIcon = true,
            )
        }

        val label = rule.onNodeWithText("알림 시간", useUnmergedTree = true)
        val value = rule.onNodeWithText("오전 8:00", useUnmergedTree = true)
        assertTrue(value.getUnclippedBoundsInRoot().top >= label.getUnclippedBoundsInRoot().bottom)
    }

    @Test
    fun emptyState_keepsMaxWidthWhenCallerFillsWidth() {
        val description = "읽었거나 읽고 있는 책을 담아보세요. ".repeat(5).trim()
        setContent(DpSize(480.dp, 844.dp)) {
            InklingEmptyState(
                icon = InklingIcons.Books,
                title = "아직 담은 책이 없어요",
                description = description,
                action = InklingButtonAction("첫 책 추가하기", onClick = {}),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        val text = bounds(description)
        assertTrue("${text.width}", text.width <= 311.dp)
        assertNear(screen().right / 2, (text.left + text.right) / 2)
    }

    @Test
    fun chipGroup_is44dpTallWithCenteredChips() {
        setContent(DpSize(390.dp, 844.dp)) {
            InklingChipGroup(Modifier.testTag("chips")) {
                InklingChip("최근에 읽은 순", selected = true, onClick = {})
                InklingChip("제목 순", selected = false, onClick = {})
            }
        }

        val group = tagBounds("chips")
        val chip = bounds("최근에 읽은 순")
        assertNear(44.dp, group.height)
        assertNear(36.dp, chip.height)
        assertNear(4.dp, chip.top - group.top)
        assertNear(8.dp, bounds("제목 순").left - chip.right)
    }

    @Test
    fun outerHeights_matchFigma() {
        val action = InklingButtonAction("첫 책 추가하기", onClick = {})
        val options = listOf(
            InklingOption("형광펜", InklingIcons.Pen),
            InklingOption("지우개", InklingIcons.Eraser),
        )
        val components = listOf<Triple<String, Int, @Composable (Modifier) -> Unit>>(
            Triple("텍스트 버튼", 44) { InklingTextButton("직접 등록하기", onClick = {}, it) },
            Triple("작은 버튼", 36) {
                InklingPrimaryButton("저장", onClick = {}, it, InklingButtonSize.Small)
            },
            Triple("섹션 제목", 28) { InklingSectionHeader("최근에 모은 문장", it, "전체", {}) },
            Triple("필드 제목", 24) { InklingFieldLabel("문장", it, isOptional = true) },
            Triple("메뉴 행", 52) { InklingMenuRow(InklingIcons.Pen, "문장 고치기", {}, it) },
            Triple("도구 버튼 묶음", 52) { InklingToolButtonGroup(options, 0, {}, it) },
            Triple("세그먼트", 48) { InklingSegmentedControl(options, 0, {}, it) },
            Triple("검색창", 48) { InklingSearchField(TextFieldState(), "제목이나 저자", it) },
            Triple("입력 칸", 80) { InklingTextField(TextFieldState(), "제목", "제목", it) },
            Triple("긴 글 입력", 96) {
                InklingTextArea(TextFieldState(), "문장", InklingTextAreaStyle.Quote, it)
            },
            Triple("날짜 칸", 64) { InklingDateField("시작한 날", "2026.11.02", {}, it) },
            Triple("빈 상태", 232) {
                InklingEmptyState(InklingIcons.Books, "책이 없어요", "책을 담아보세요.", action, it)
            },
            Triple("보조 버튼 빈 상태", 232) {
                InklingEmptyState(
                    icon = InklingIcons.Search,
                    title = "책이 없어요",
                    description = "조건을 바꿔보세요.",
                    action = action,
                    modifier = it,
                    actionStyle = EmptyStateActionStyle.Secondary,
                )
            },
            Triple("구분선", 1) { InklingDivider(it) },
        )
        rule.setContent {
            // 밀도가 정수여야 여러 줄의 높이를 더할 때 반올림 오차가 쌓이지 않는다.
            CompositionLocalProvider(LocalDensity provides Density(density = 2f)) {
                InklingTheme {
                    Column(Modifier.verticalScroll(rememberScrollState()).requiredWidth(350.dp)) {
                        components.forEach { (name, _, component) ->
                            component(Modifier.testTag(name))
                        }
                    }
                }
            }
        }

        val mismatches = components.mapNotNull { (name, expected, _) ->
            val measured = tagBounds(name).height.value
            "$name: Figma $expected, 측정 $measured".takeIf { abs(measured - expected) > 1f }
        }
        assertEquals(emptyList<String>(), mismatches)
    }

    private fun setActionBar(
        size: DpSize,
        fontScale: Float = 1f,
        insets: SystemAreas = SystemAreas(),
        primary: String = "저장하기",
        secondary: String = "취소",
    ) = setContent(size, fontScale, insets) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            InklingBottomActionBar(
                primaryAction = InklingButtonAction(primary, onClick = {}),
                secondaryAction = InklingButtonAction(secondary, onClick = {}),
            )
        }
    }

    private fun setContent(
        size: DpSize,
        fontScale: Float = 1f,
        insets: SystemAreas = SystemAreas(),
        content: @Composable () -> Unit,
    ) = rule.setContent {
        DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) {
            // ForcedSize가 밀도를 바꾸므로 그 안에서 dp를 px로 바꾼다.
            val systemAreas = insets.toCompat(LocalDensity.current.density)
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(systemAreas)) {
                // WindowInsets가 창 정보를 새로 만들므로 창 크기는 그 안에서 다시 정한다.
                DeviceConfigurationOverride(
                    DeviceConfigurationOverride.WindowSize(size) then
                        DeviceConfigurationOverride.FontScale(fontScale),
                ) {
                    InklingTheme { Box(Modifier.fillMaxSize().testTag(SCREEN)) { content() } }
                }
            }
        }
    }

    private fun screen(): DpRect = tagBounds(SCREEN)

    private fun tagBounds(tag: String): DpRect =
        rule.onNodeWithTag(tag).getUnclippedBoundsInRoot()

    private fun bounds(text: String): DpRect =
        rule.onNodeWithText(text).getUnclippedBoundsInRoot()

    /** 가운데 정렬한 글은 hasVisualOverflow가 들어가는데도 true라서 줄의 폭을 직접 잰다. */
    private fun assertWholeTextVisible(text: String) {
        val results = mutableListOf<TextLayoutResult>()
        rule.onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { getLayout ->
                check(getLayout(results))
            }
        val layout = results.single()
        val widestLine = (0 until layout.lineCount).maxOf {
            layout.getLineRight(it) - layout.getLineLeft(it)
        }
        assertFalse(layout.didOverflowHeight)
        assertTrue("$text: $widestLine > ${layout.size.width}", widestLine <= layout.size.width + 1)
    }

    private fun assertNear(expected: Dp, actual: Dp) =
        assertEquals(expected.value, actual.value, 1f)
}

private const val SCREEN = "screen"

/** 화면의 시스템 영역 크기(dp). */
private data class SystemAreas(
    val ime: Int = 0,
    val navigationBottom: Int = 0,
    val navigationRight: Int = 0,
    val cutoutLeft: Int = 0,
) {
    fun toCompat(density: Float): WindowInsetsCompat {
        fun px(dp: Int) = (dp * density).toInt()
        return WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, px(ime)))
            .setInsets(
                WindowInsetsCompat.Type.navigationBars(),
                Insets.of(0, 0, px(navigationRight), px(navigationBottom)),
            )
            .setInsets(
                WindowInsetsCompat.Type.displayCutout(),
                Insets.of(px(cutoutLeft), 0, 0, 0),
            )
            .build()
    }
}
