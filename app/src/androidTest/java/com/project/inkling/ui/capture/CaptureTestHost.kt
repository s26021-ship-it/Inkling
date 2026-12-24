package com.project.inkling.ui.capture

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.DeviceCurrentTime
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.InMemoryBookRepository
import com.project.inkling.data.repository.InMemoryRecordStore
import com.project.inkling.data.repository.InMemorySettingsRepository
import com.project.inkling.data.repository.InitialRecords
import com.project.inkling.data.repository.InitialRecordsProvider
import com.project.inkling.data.repository.SettingsRepository
import com.project.inkling.domain.BookSource
import com.project.inkling.domain.NewBook
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking

/** 앱에 연결되기 전이라 화면이 쓰는 것을 테스트에서 직접 만든다. */
internal class CaptureTestHost(
    bookTitle: String? = null,
    val source: CaptureSource = SampleCaptureSource(),
) {
    private val store = InMemoryRecordStore(
        initialRecordsProvider = object : InitialRecordsProvider {
            override fun createInitialRecords() = InitialRecords()
        },
        applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    )
    private val books: BookRepository = InMemoryBookRepository(store, DeviceCurrentTime())
    private val settings: SettingsRepository = InMemorySettingsRepository(store)

    init {
        if (bookTitle != null) {
            runBlocking {
                books.addBook(NewBook("book", bookTitle, "생텍쥐페리", source = BookSource.LIBRARY))
                settings.setLastSelectedBook("book")
            }
        }
    }

    val captureViewModel by lazy { CaptureViewModel(SavedStateHandle(), source, books, settings) }
    val underlineViewModel by lazy {
        UnderlineViewModel(SavedStateHandle(), source, books, settings)
    }
}

/** MainActivity와 같은 시스템 바 설정으로 시작한다. */
internal fun ComponentActivity.enableAppEdgeToEdge() {
    val style = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
}
