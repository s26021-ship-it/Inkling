package com.project.inkling.ui.settings

import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.project.inkling.data.DeviceCurrentTime
import com.project.inkling.data.backup.BackupCreateResult
import com.project.inkling.data.backup.BackupFile
import com.project.inkling.data.backup.BackupReadResult
import com.project.inkling.data.backup.BackupRepository
import com.project.inkling.data.backup.ImportedCounts
import com.project.inkling.data.backup.backupOf
import com.project.inkling.data.backup.sampleBook
import com.project.inkling.data.backup.sampleQuote
import com.project.inkling.data.repository.InMemoryBookRepository
import com.project.inkling.data.repository.InMemoryQuoteRepository
import com.project.inkling.data.repository.InMemoryRecordStore
import com.project.inkling.data.repository.InMemoryRecordsRepository
import com.project.inkling.data.repository.InMemorySettingsRepository
import com.project.inkling.data.repository.InitialRecords
import com.project.inkling.data.repository.InitialRecordsProvider
import com.project.inkling.domain.QuoteFont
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
    private var backCount = 0
    private var importedCount = 0
    private val backups = FakeBackupRepository()
    private val backupViewModel = BackupViewModel(backups, currentTime)
    private val documentPicker = FakeDocumentPicker()
    private var termsUrl: String? = null
    private var privacyPolicyUrl: String? = null
    private var isBrowserMissing = false
    private val openedAddresses = mutableListOf<String?>()

    private val route: @Composable () -> Unit = {
        InklingTheme {
            val activityContext = LocalContext.current
            val browser = object : ContextWrapper(activityContext) {
                override fun startActivity(intent: Intent) {
                    if (isBrowserMissing) throw ActivityNotFoundException()
                    openedAddresses += intent.dataString
                }
            }
            CompositionLocalProvider(
                LocalActivityResultRegistryOwner provides documentPicker,
                LocalContext provides browser,
            ) {
                SettingsRoute(
                    onBackClick = { backCount++ },
                    onOpenNotificationSettings = { openSettingsCount++ },
                    onRecordsCleared = { clearedCount++ },
                    isNotificationPermitted = isPermitted,
                    onRecordsImported = { importedCount++ },
                    termsUrl = termsUrl,
                    privacyPolicyUrl = privacyPolicyUrl,
                    viewModel = viewModel,
                    backupViewModel = backupViewModel,
                )
            }
        }
    }

    @Test
    fun route_connectsEachCallbackToItsOwnControl() {
        rule.setContent(route)

        rule.onNodeWithContentDescription("뒤로").performClick()

        rule.runOnIdle {
            assertEquals(1, backCount)
            assertEquals(0, clearedCount)
            assertEquals(0, openSettingsCount)
        }
    }

    @Test
    fun createBackup_asksThenSavesToThePickedDocument() {
        rule.setContent(route)

        rule.onNodeWithText("백업 파일 만들기").performScrollTo().performClick()
        rule.onNodeWithText("백업 파일을 만들까요?").assertIsDisplayed()
        rule.onNodeWithText("파일 만들기").performClick()

        rule.onNodeWithText("백업 파일을 만들었어요").assertIsDisplayed()
        rule.runOnIdle {
            assertEquals(
                listOf<Any?>("inkling-backup-${currentTime.today()}.json"),
                documentPicker.launchedInputs,
            )
            assertEquals(listOf(PICKED_DOCUMENT_URI), backups.createdUris)
        }
    }

    @Test
    fun importBackup_showsCountsAndReportsNewRecordsOnce() {
        val restorationTester = StateRestorationTester(rule)
        restorationTester.setContent(route)

        rule.onNodeWithText("백업 파일 가져오기").performScrollTo().performClick()
        rule.onNodeWithText("책 1권과 문장 2개가 들어 있어요. 지금 기록은 그대로 두고 없는 기록만 더해요.")
            .assertIsDisplayed()
        rule.runOnIdle { assertEquals(0, importedCount) }
        rule.onNodeWithText("가져오기").performClick()

        rule.onNodeWithText("책 0권과 문장 2개를 가져왔어요").assertIsDisplayed()
        restorationTester.emulateSavedInstanceStateRestore()
        rule.runOnIdle { assertEquals(1, importedCount) }
    }

    @Test
    fun cancelledOrMissingPicker_leavesTheScreenUsable() {
        documentPicker.pickedUri = null
        rule.setContent(route)
        rule.onNodeWithText("백업 파일 가져오기").performScrollTo().performClick()
        rule.onNodeWithText("백업 파일을 가져올까요?").assertDoesNotExist()

        documentPicker.isMissing = true
        rule.onNodeWithText("백업 파일 가져오기").performClick()
        rule.onNodeWithText("파일을 읽지 못했어요. 다시 시도해 주세요").assertIsDisplayed()

        rule.onNodeWithText("백업 파일 만들기").performClick()
        rule.onNodeWithText("파일 만들기").performClick()
        rule.onNodeWithText("백업 파일을 만들지 못했어요. 다시 시도해 주세요").assertIsDisplayed()
    }

    @Test
    fun documentRows_showPreparingToast() {
        rule.setContent(route)

        rule.onNodeWithText("이용약관").performScrollTo().performClick()
        rule.onNodeWithText("아직 준비 중이에요").assertIsDisplayed()
        rule.onNodeWithText("개인정보 처리방침").performScrollTo().performClick()
        rule.onNodeWithText("아직 준비 중이에요").assertIsDisplayed()
    }

    @Test
    fun documentRows_openTheirAddress_orSayThereIsNoBrowser() {
        termsUrl = "https://proxy.example/terms"
        privacyPolicyUrl = "https://proxy.example/privacy"
        rule.setContent(route)

        rule.onNodeWithText("이용약관").performScrollTo().performClick()
        rule.onNodeWithText("개인정보 처리방침").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(listOf<String?>(termsUrl, privacyPolicyUrl), openedAddresses) }

        isBrowserMissing = true
        rule.onNodeWithText("이용약관").performScrollTo().performClick()
        rule.onNodeWithText("열 수 있는 브라우저가 없어요").assertIsDisplayed()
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
    fun quoteFontSheet_staysOpenAfterRestoreAndSavesChoice() {
        val restorationTester = StateRestorationTester(rule)
        runBlocking { settings.setQuoteFont(QuoteFont.GOWUN_DODUM) }
        restorationTester.setContent(route)
        rule.onNodeWithText("문장 글꼴").performScrollTo().performClick()

        restorationTester.emulateSavedInstanceStateRestore()
        fontRow("고운돋움").assertIsSelected()
        rule.passDoubleTapTime()
        fontRow("나눔명조").performScrollTo().performClick()

        rule.onNode(isSelectable()).assertDoesNotExist()
        rule.onNodeWithText("나눔명조").assertExists()
        assertEquals(QuoteFont.NANUM_MYEONGJO, savedSettings().quoteFont)
    }

    private fun fontRow(name: String) = rule.onNode(hasText(name) and isSelectable())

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

    private class FakeBackupRepository : BackupRepository {
        val createdUris = mutableListOf<String>()

        override suspend fun countBooks() = 1

        override suspend fun createBackup(documentUri: String): BackupCreateResult {
            createdUris += documentUri
            return BackupCreateResult.CREATED
        }

        override suspend fun readBackup(documentUri: String) = BackupReadResult.Ready(
            backupOf(
                books = listOf(sampleBook("b")),
                quotes = listOf(sampleQuote("1", "b"), sampleQuote("2", "b")),
            ),
        )

        override suspend fun importBackup(file: BackupFile) = ImportedCounts(books = 0, quotes = 2)
    }
}
