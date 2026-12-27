package com.project.inkling.ui

import android.accessibilityservice.AccessibilityService
import android.content.ContentUris
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.di.MemoryRecordsRule
import com.project.inkling.ui.home.HomeRoute
import com.project.inkling.ui.home.NotificationGuideRoute
import com.project.inkling.ui.permission.NotificationPermission
import com.project.inkling.ui.share.ShareRoute
import com.project.inkling.ui.theme.InklingColors
import com.project.inkling.ui.theme.InklingTheme
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.koin.mp.KoinPlatform

/** 앱의 Koin에 올라간 ViewModel까지 실제로 이어 누른다. debug 견본 데이터를 쓴다. */
class FeatureRouteTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MemoryRecordsRule()).around(compose)

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test
    fun home_otherQuoteChangesTheCard() {
        show { HomeRoute({}, {}, {}, {}, {}, {}) }
        waitForText("새는 알에서 나오려고 투쟁한다.\n알은 세계이다.")

        compose.onNodeWithText("다른 문장").performClick()

        waitForText("새는 알에서 나오려고 투쟁한다.\n알은 세계이다.", isShown = false)
    }

    @Test
    fun share_saveWritesTheCardToGallery_thenShareOpensChooser() {
        show { ShareRoute(quoteId = DEMIAN_QUOTE_ID, onBackClick = {}) }
        waitForText("이미지 저장")

        val saved = saveAndRead()
        assertEquals(1080, saved.width)
        assertEquals(1350, saved.height)

        val sharedBefore = sharedFileNames()
        compose.onNodeWithText("공유하기").performClick()
        compose.waitUntil(TIMEOUT_MILLIS) {
            val activePackage = instrumentation.uiAutomation.rootInActiveWindow?.packageName
            (sharedFileNames() - sharedBefore).size == 1 &&
                activePackage != null &&
                activePackage != context.packageName
        }
        // 공유 창이 남아 있으면 뒤의 테스트가 창 포커스를 얻지 못한다.
        instrumentation.uiAutomation.performGlobalAction(
            AccessibilityService.GLOBAL_ACTION_BACK,
        )
        compose.waitUntil(TIMEOUT_MILLIS) { compose.activity.hasWindowFocus() }
    }

    @Test
    fun share_savedImageFollowsBackgroundAndThoughtToggle() {
        show { ShareRoute(quoteId = DEMIAN_QUOTE_ID, onBackClick = {}) }
        waitForText("이미지 저장")

        compose.onNodeWithText("초록").performScrollTo().performClick()
        val withoutThought = saveAndRead()
        compose.onNodeWithText("나의 생각 넣기").performScrollTo().performClick()
        val withThought = saveAndRead()

        val green = InklingColors().card.green.background.toArgb()
        assertEquals(green, withoutThought.getPixel(EDGE_X, EDGE_Y))
        assertEquals(green, withThought.getPixel(EDGE_X, EDGE_Y))
        assertFalse(withoutThought.sameAs(withThought))
    }

    @Test
    fun notificationGuide_acceptSavesSettingsAndClosesOnce() {
        var closedCount = 0
        show {
            NotificationGuideRoute(onClosed = { closedCount++ }, permission = permission)
        }
        waitForText("알림 받기")

        compose.onNodeWithText("알림 받기").performClick()
        compose.waitUntil(TIMEOUT_MILLIS) { closedCount > 0 }
        compose.waitForIdle()

        assertEquals(1, closedCount)
        assertEquals(0, permission.requestCount)
        assertTrue(settings().isNotificationEnabled)
        assertTrue(settings().isNotificationGuideSeen)
    }

    @Test
    fun notificationGuide_laterClosesOnceWithoutEnabling() {
        assertDismissClosesOnce { onNodeWithText("나중에") }
    }

    @Test
    fun notificationGuide_closeButtonClosesOnceWithoutEnabling() {
        assertDismissClosesOnce { onNodeWithContentDescription("닫기") }
    }

    private fun assertDismissClosesOnce(
        button: SemanticsNodeInteractionsProvider.() -> SemanticsNodeInteraction,
    ) {
        val wasEnabled = settings().isNotificationEnabled
        var closedCount = 0
        show {
            NotificationGuideRoute(onClosed = { closedCount++ }, permission = permission)
        }
        waitForText("알림 받기")

        compose.button().performClick()
        compose.waitUntil(TIMEOUT_MILLIS) { closedCount > 0 }
        compose.waitForIdle()

        assertEquals(1, closedCount)
        assertEquals(wasEnabled, settings().isNotificationEnabled)
        assertTrue(settings().isNotificationGuideSeen)
    }

    /** 권한 요청 창은 시험에서 누를 수 없어 이미 허용한 것으로 둔다. */
    private class GrantedPermission : NotificationPermission {
        var requestCount = 0
        override val isGranted = true

        override fun request() {
            requestCount++
        }

        override fun openSettings() = Unit
    }

    private val permission = GrantedPermission()

    private val wasNotificationEnabled = settings().isNotificationEnabled

    /** 켬은 기기 파일에 남고 실제 알람까지 예약하므로 시험 전 값으로 되돌린다. */
    @After
    fun restoreNotificationSetting() = runBlocking {
        KoinPlatform.getKoin().get<SettingsRepository>()
            .setNotificationEnabled(wasNotificationEnabled)
    }

    private fun settings() = runBlocking {
        KoinPlatform.getKoin().get<SettingsRepository>().observeSettings().first()
    }

    /** 저장 버튼을 누르고, 새로 생긴 그림을 읽은 뒤 지운다. */
    private fun saveAndRead(): Bitmap {
        val before = galleryIds()
        compose.onNodeWithText("이미지 저장").performClick()
        compose.waitUntil(TIMEOUT_MILLIS) { (galleryIds() - before).isNotEmpty() }
        waitForText("이미지를 저장했어요")
        val added = galleryIds() - before
        assertEquals(1, added.size)
        val uri = ContentUris.withAppendedId(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            added.first(),
        )
        val saved = checkNotNull(
            context.contentResolver.openInputStream(uri)?.use(BitmapFactory::decodeStream),
        )
        context.contentResolver.delete(uri, null, null)
        return saved
    }

    private fun sharedFileNames(): Set<String> =
        File(context.cacheDir, "share_cards").list().orEmpty().toSet()

    private fun show(content: @Composable () -> Unit) {
        compose.setContent { InklingTheme { content() } }
    }

    private fun waitForText(text: String, isShown: Boolean = true) {
        compose.waitUntil(TIMEOUT_MILLIS) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() == isShown
        }
    }

    private fun galleryIds(): Set<Long> {
        val ids = mutableSetOf<Long>()
        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Images.Media._ID),
            "${MediaStore.Images.Media.DISPLAY_NAME} LIKE ?",
            arrayOf("Inkling_%"),
            null,
        )?.use { cursor ->
            while (cursor.moveToNext()) ids += cursor.getLong(0)
        }
        return ids
    }

    private companion object {
        const val DEMIAN_QUOTE_ID = "sample-quote-demian-2"
        const val TIMEOUT_MILLIS = 10_000L
        // 내보낸 1080x1350 그림에서 안쪽 테두리 밖의 바탕색 자리
        const val EDGE_X = 20
        const val EDGE_Y = 675
    }
}
