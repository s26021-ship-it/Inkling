package com.project.inkling.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.project.inkling.data.DeviceCurrentTime
import com.project.inkling.data.repository.InMemoryBookRepository
import com.project.inkling.data.repository.InMemoryQuoteRepository
import com.project.inkling.data.repository.InMemoryRecordStore
import com.project.inkling.data.repository.InMemoryRecordsRepository
import com.project.inkling.data.repository.InMemorySettingsRepository
import com.project.inkling.data.repository.InitialRecords
import com.project.inkling.data.repository.InitialRecordsProvider
import com.project.inkling.ui.theme.InklingTheme
import java.time.LocalTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsRouteTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val recordStore = InMemoryRecordStore(
        object : InitialRecordsProvider {
            override fun createInitialRecords() = InitialRecords()
        },
        CoroutineScope(SupervisorJob() + Dispatchers.Default),
    )
    private val currentTime = DeviceCurrentTime()
    private val settings = InMemorySettingsRepository(recordStore)
    private val viewModel = SettingsViewModel(
        InMemoryBookRepository(recordStore, currentTime),
        InMemoryQuoteRepository(recordStore, currentTime),
        settings,
        InMemoryRecordsRepository(recordStore),
        currentTime,
    )

    private var isPermitted by mutableStateOf(true)
    private var clearedCount = 0
    private var openSettingsCount = 0
    private val navigationEvents = mutableListOf<String>()

    private val route: @Composable () -> Unit = {
        InklingTheme {
            SettingsRoute(
                onBackClick = { navigationEvents += "back" },
                onOpenNotificationSettings = { openSettingsCount++ },
                onCreateBackup = { navigationEvents += "createBackup" },
                onImportBackup = { navigationEvents += "importBackup" },
                onRecordsCleared = { clearedCount++ },
                isNotificationPermitted = isPermitted,
                viewModel = viewModel,
            )
        }
    }

    @Test
    fun route_connectsEachCallbackToItsOwnControl() {
        rule.setContent(route)

        rule.onNodeWithContentDescription("뒤로").performClick()
        rule.runOnIdle { assertEquals(listOf("back"), navigationEvents) }
        rule.onNodeWithText("백업 파일 만들기").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(listOf("back", "createBackup"), navigationEvents) }
        rule.onNodeWithText("백업 파일 가져오기").performScrollTo().performClick()
        rule.runOnIdle {
            assertEquals(listOf("back", "createBackup", "importBackup"), navigationEvents)
            assertEquals(0, clearedCount)
            assertEquals(0, openSettingsCount)
        }
    }

    @Test
    fun documentRows_showPreparingToast() {
        rule.setContent(route)

        rule.onNodeWithText("이용약관").performClick()
        rule.onNodeWithText("아직 준비 중이에요").assertIsDisplayed()
        rule.onNodeWithText("개인정보 처리방침").performClick()
        rule.onNodeWithText("아직 준비 중이에요").assertIsDisplayed()
    }

    @Test
    fun appVersion_isReadFromPackage() {
        rule.setContent(route)

        val versionName = rule.activity.packageManager
            .getPackageInfo(rule.activity.packageName, 0)
            .versionName!!
        rule.onNodeWithText(versionName).assertExists()
    }

    @Test
    fun deleteConfirm_reportsClearedOnceEvenAfterRestore() {
        val restorationTester = StateRestorationTester(rule)
        restorationTester.setContent(route)
        rule.onNodeWithText("모든 기록 지우기").performScrollTo().performClick()

        restorationTester.emulateSavedInstanceStateRestore()
        rule.onNodeWithText("모든 기록을 지울까요?").assertIsDisplayed()
        rule.onNodeWithText("삭제하기").performClick()
        rule.runOnIdle { assertEquals(1, clearedCount) }

        restorationTester.emulateSavedInstanceStateRestore()
        rule.onNodeWithText("모든 기록을 지울까요?").assertDoesNotExist()
        rule.runOnIdle { assertEquals(1, clearedCount) }
    }

    @Test
    fun timeSheet_keepsSelectionAfterRestoreAndSavesOnConfirm() {
        val restorationTester = StateRestorationTester(rule)
        restorationTester.setContent(route)
        rule.onNodeWithText("알림 시간").performClick()
        rule.onNodeWithContentDescription("1시간 늘리기").performClick()

        restorationTester.emulateSavedInstanceStateRestore()
        rule.onNodeWithText("9시").assertIsDisplayed()
        rule.onNodeWithText("이 시간으로 바꾸기").performClick()

        rule.onNodeWithText("오전 9:00").assertExists()
        assertEquals(LocalTime.of(9, 0), savedSettings().notificationTime)
    }

    @Test
    fun timeSheet_closeDiscardsSelection() {
        rule.setContent(route)
        rule.onNodeWithText("알림 시간").performClick()
        rule.onNodeWithContentDescription("1시간 늘리기").performClick()

        rule.onNodeWithContentDescription("닫기").performClick()

        rule.onNodeWithText("이 시간으로 바꾸기").assertDoesNotExist()
        assertEquals(LocalTime.of(8, 0), savedSettings().notificationTime)
    }

    @Test
    fun losingPermission_closesTimeSheetAndTurningOnAsksForIt() {
        rule.setContent(route)
        rule.onNodeWithText("알림 시간").performClick()

        rule.runOnIdle { isPermitted = false }
        rule.onNodeWithText("이 시간으로 바꾸기").assertDoesNotExist()
        rule.onNodeWithText("오늘의 문장 알림").performClick()
        rule.runOnIdle { isPermitted = true }

        rule.onNodeWithText("이 시간으로 바꾸기").assertDoesNotExist()
        assertEquals(1, openSettingsCount)
        // 권한 없이 켜려 한 뜻은 남아, 허용하고 돌아오면 켜진 모양이 된다.
        assertTrue(savedSettings().isNotificationEnabled)
    }

    private fun savedSettings() = runBlocking { settings.observeSettings().first() }
}
