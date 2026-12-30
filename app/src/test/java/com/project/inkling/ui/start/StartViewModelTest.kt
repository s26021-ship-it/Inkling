package com.project.inkling.ui.start

import com.project.inkling.R
import com.project.inkling.data.repository.InMemoryRecordStore
import com.project.inkling.data.repository.InMemorySettingsRepository
import com.project.inkling.data.repository.InitialRecords
import com.project.inkling.data.repository.InitialRecordsProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StartViewModelTest {
    private val settings = InMemorySettingsRepository(
        InMemoryRecordStore(
            object : InitialRecordsProvider {
                override fun createInitialRecords() = InitialRecords()
            },
            TestScope(),
        ),
    )

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun documentNotices_doNotMarkTheStartScreenSeen_andCanBeDismissed() = runTest {
        val viewModel = StartViewModel(settings)

        viewModel.showPreparingToast()
        assertEquals(StartToast(1, R.string.settings_preparing), viewModel.toast.value)
        viewModel.showNoBrowserToast()
        val latest = StartToast(2, R.string.settings_no_browser)
        viewModel.dismissToast(1)
        assertEquals(latest, viewModel.toast.value)
        viewModel.dismissToast(2)

        assertNull(viewModel.toast.value)
        assertEquals(false, settings.observeSettings().first().isStartScreenSeen)
    }
}
