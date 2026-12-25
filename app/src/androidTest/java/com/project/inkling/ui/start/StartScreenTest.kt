package com.project.inkling.ui.start

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.project.inkling.ui.theme.InklingTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class StartScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    @Test
    fun agreementLinks_haveFullTouchTargets() = assertLinks(DpSize(390.dp, 844.dp), 1f)

    @Test
    fun agreementLinks_haveFullTouchTargetsWithLargeFont() =
        assertLinks(DpSize(320.dp, 640.dp), 2f)

    @Test
    fun agreementText_opensItsOwnLink_390dp() = assertTextTaps(DpSize(390.dp, 844.dp), 1f)

    @Test
    fun agreementText_opensItsOwnLink_390dp200() = assertTextTaps(DpSize(390.dp, 844.dp), 2f)

    @Test
    fun agreementText_opensItsOwnLink_360dp150() = assertTextTaps(DpSize(360.dp, 640.dp), 1.5f)

    @Test
    fun agreementText_opensItsOwnLink_360dp200() = assertTextTaps(DpSize(360.dp, 640.dp), 2f)

    @Test
    fun agreementText_opensItsOwnLink_411dp180() = assertTextTaps(DpSize(411.dp, 891.dp), 1.8f)

    @Test
    fun agreementText_opensItsOwnLink_320dp130() = assertTextTaps(DpSize(320.dp, 640.dp), 1.3f)

    @Test
    fun agreementText_opensItsOwnLink_320dp200() = assertTextTaps(DpSize(320.dp, 640.dp), 2f)

    /** 링크 글자의 위, 가운데, 아래를 눌러 그 링크만 열리는지 본다. */
    private fun assertTextTaps(size: DpSize, fontScale: Float) {
        show(size, fontScale)
        val agreement = compose.onNodeWithText("시작하면", substring = true).performScrollTo()
        val layouts = mutableListOf<TextLayoutResult>()
        agreement.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        val text = layout.layoutInput.text.text.replace('\u00A0', ' ')
        val origin = agreement.fetchSemanticsNode().positionInRoot

        listOf("이용약관" to "terms", "개인정보 처리방침" to "privacy").forEach { (name, event) ->
            val start = text.indexOf(name)
            (start until start + name.length).filter { text[it] != ' ' }.forEach { index ->
                val box = layout.getBoundingBox(index)
                listOf(box.top + 2f, box.center.y, box.bottom - 2f).forEach { y ->
                    events.clear()
                    compose.onRoot().performTouchInput {
                        click(origin + Offset(box.center.x, y))
                    }
                    compose.waitForIdle()
                    assertEquals("${text[index]} y=$y", listOf(event), events)
                }
            }
        }
    }

    private fun show(size: DpSize, fontScale: Float) {
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(size) then
                    DeviceConfigurationOverride.FontScale(fontScale),
            ) {
                InklingTheme {
                    StartScreen(
                        preparingToastId = null,
                        onStartClick = {},
                        onTermsClick = { events += "terms" },
                        onPrivacyPolicyClick = { events += "privacy" },
                        onToastDismiss = {},
                    )
                }
            }
        }
    }

    private fun assertLinks(size: DpSize, fontScale: Float) {
        show(size, fontScale)
        val names = listOf("이용약관", "개인정보 처리방침")
        names.forEach { name ->
            compose.onNodeWithContentDescription(name)
                .performScrollTo()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
                .performClick()
        }
        // 스크롤이 끝난 같은 상태에서 위치를 잰다.
        val (terms, privacy) = names.map {
            compose.onNodeWithContentDescription(it).getUnclippedBoundsInRoot()
        }
        val button = compose.onNodeWithText("시작하기").getUnclippedBoundsInRoot()

        assertEquals(listOf("terms", "privacy"), events)
        assertTrue("링크가 버튼을 가리지 않는다", terms.top >= button.bottom)
        assertTrue(
            "두 링크가 겹치지 않는다",
            terms.bottom <= privacy.top || terms.right <= privacy.left,
        )
    }
}
