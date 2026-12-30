package com.project.inkling.ui.home

import com.project.inkling.data.repository.RecordTestFixture
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationGuideViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun uiState_showsSavedTime_andDoesNotMarkSeenByItself() = runTest(dispatcher) {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.settings.setNotificationTime(LocalTime.of(21, 30))
        val viewModel = NotificationGuideViewModel(fixture.settings)
        val subscription = viewModel.uiState.launchIn(this)

        assertEquals(LocalTime.of(21, 30), viewModel.uiState.value.notificationTime)
        assertFalse(viewModel.uiState.value.isFinished)
        assertFalse(fixture.settings.observeSettings().first().isNotificationGuideSeen)
        subscription.cancel()
    }

    @Test
    fun granted_thenDismiss_enablesNotificationAndMarksSeen() = runTest(dispatcher) {
        val fixture = RecordTestFixture(backgroundScope)
        val viewModel = NotificationGuideViewModel(fixture.settings)
        val subscription = viewModel.uiState.launchIn(this)

        viewModel.onPermissionAnswered(isGranted = true)
        viewModel.onPermissionAnswered(isGranted = true)
        viewModel.onSheetDismissed()

        val settings = fixture.settings.observeSettings().first()
        assertTrue(settings.isNotificationEnabled)
        assertTrue(settings.isNotificationGuideSeen)
        assertTrue(viewModel.uiState.value.isFinished)
        subscription.cancel()
    }

    @Test
    fun denied_thenDismiss_savesOffAndMarksSeen() = runTest(dispatcher) {
        val fixture = RecordTestFixture(backgroundScope)
        val viewModel = NotificationGuideViewModel(fixture.settings)
        val subscription = viewModel.uiState.launchIn(this)

        viewModel.onPermissionAnswered(isGranted = false)
        viewModel.onSheetDismissed()

        val settings = fixture.settings.observeSettings().first()
        assertFalse(settings.isNotificationEnabled)
        assertTrue(settings.isNotificationGuideSeen)
        assertTrue(viewModel.uiState.value.isFinished)
        subscription.cancel()
    }

    @Test
    fun denied_turnsOffPreviouslyEnabledNotification() = runTest(dispatcher) {
        val fixture = RecordTestFixture(backgroundScope)
        fixture.settings.setNotificationEnabled(true)
        val viewModel = NotificationGuideViewModel(fixture.settings)

        viewModel.onPermissionAnswered(isGranted = false)

        assertFalse(fixture.settings.observeSettings().first().isNotificationEnabled)
    }

    @Test
    fun dismissOnly_marksSeenWithoutEnabling_andFinishIsConsumed() = runTest(dispatcher) {
        val fixture = RecordTestFixture(backgroundScope)
        val viewModel = NotificationGuideViewModel(fixture.settings)
        val subscription = viewModel.uiState.launchIn(this)

        viewModel.onSheetDismissed()
        viewModel.onFinishHandled()

        val settings = fixture.settings.observeSettings().first()
        assertFalse(settings.isNotificationEnabled)
        assertTrue(settings.isNotificationGuideSeen)
        assertFalse(viewModel.uiState.value.isFinished)
        subscription.cancel()
    }
}
