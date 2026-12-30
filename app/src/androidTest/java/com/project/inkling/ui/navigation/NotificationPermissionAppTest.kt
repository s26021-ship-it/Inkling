package com.project.inkling.ui.navigation

import android.Manifest
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import com.project.inkling.data.repository.InMemorySettingsRepository
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.di.MemoryRecordsRule
import com.project.inkling.ui.home.NotificationGuideRoute
import com.project.inkling.ui.theme.InklingTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.koin.dsl.module
import org.koin.mp.KoinPlatform

/**
 * 설정의 알림 스위치와 알림 안내에서 권한 요청의 결과가 저장과 기기 설정 열기로 이어지는지 본다.
 * 요청 창은 띄우지 않으며, 알림 권한을 아직 묻지 않은 새 설치에서만 돈다.
 */
class NotificationPermissionAppTest {
    private val memorySettings = module {
        single<SettingsRepository> { get<InMemorySettingsRepository>() }
    }

    private val rule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(MemoryRecordsRule(memorySettings)).around(rule)

    private val openedActions = mutableListOf<String?>()
    private var requestCount = 0

    @Test
    fun firstRequestDismissed_savesOffAndStaysInApp() {
        requestFromSettings(isGrantedByDialog = false)

        assertFalse(settings().isNotificationEnabled)
        assertEquals(emptyList<String?>(), openedActions)
    }

    @Test
    fun blockedAfterRationaleWasShown_opensNotificationSettings() {
        runBlocking { repository().markNotificationRationaleSeen() }

        requestFromSettings(isGrantedByDialog = false)

        assertFalse(settings().isNotificationEnabled)
        assertEquals(listOf<String?>(Settings.ACTION_APP_NOTIFICATION_SETTINGS), openedActions)
    }

    @Test
    fun permissionGrantedButNotificationsBlocked_opensNotificationSettings() {
        requestFromSettings(isGrantedByDialog = true)

        assertFalse(settings().isNotificationEnabled)
        assertEquals(listOf<String?>(Settings.ACTION_APP_NOTIFICATION_SETTINGS), openedActions)
    }

    @Test
    fun guideRequestDenied_savesOffAndCloses() {
        assumeNeverAsked()
        runBlocking { repository().setNotificationEnabled(true) }
        val registryOwner = answeringRegistry(isGranted = false)
        var closedCount = 0
        rule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner) {
                InklingTheme { NotificationGuideRoute(onClosed = { closedCount++ }) }
            }
        }
        waitForText("알림 받기")

        rule.onNodeWithText("알림 받기").performClick()
        rule.waitUntil(TIMEOUT_MILLIS) { closedCount > 0 }

        assertEquals(1, requestCount)
        assertFalse(settings().isNotificationEnabled)
    }

    /** 켬으로 저장된 상태에서 스위치를 눌러, 결과가 실제로 저장되는지도 함께 본다. */
    private fun requestFromSettings(isGrantedByDialog: Boolean) {
        assumeNeverAsked()
        runBlocking {
            repository().markStartScreenSeen()
            repository().setNotificationEnabled(true)
        }
        val registryOwner = answeringRegistry(isGrantedByDialog)
        rule.setContent {
            val activityContext = LocalContext.current
            val recordingContext = object : ContextWrapper(activityContext) {
                override fun startActivity(intent: Intent) {
                    openedActions += intent.action
                }
            }
            CompositionLocalProvider(
                LocalActivityResultRegistryOwner provides registryOwner,
                LocalContext provides recordingContext,
            ) {
                InklingTheme { InklingApp(widgetQuoteId = null, onWidgetQuoteHandled = {}) }
            }
        }
        waitForText("최근에 모은 문장")
        rule.onNodeWithContentDescription("내 정보").performClick()
        waitForText("오늘의 문장 알림")

        rule.onNodeWithText("오늘의 문장 알림").performClick()

        rule.waitUntil(TIMEOUT_MILLIS) { requestCount == 1 && !settings().isNotificationEnabled }
        rule.waitForIdle()
    }

    private fun assumeNeverAsked() = assumeTrue(
        rule.activity.checkSelfPermission(PERMISSION) != PackageManager.PERMISSION_GRANTED &&
            !rule.activity.shouldShowRequestPermissionRationale(PERMISSION),
    )

    private fun answeringRegistry(isGranted: Boolean) = object : ActivityResultRegistryOwner {
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                requestCount++
                dispatchResult(requestCode, isGranted)
            }
        }
    }

    private fun waitForText(text: String) = rule.waitUntil(TIMEOUT_MILLIS) {
        rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun repository() = KoinPlatform.getKoin().get<SettingsRepository>()

    private fun settings() = runBlocking { repository().observeSettings().first() }

    private companion object {
        const val PERMISSION = Manifest.permission.POST_NOTIFICATIONS
        const val TIMEOUT_MILLIS = 10_000L
    }
}
