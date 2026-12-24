package com.project.inkling.ui.capture

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
    val recognizer: PageRecognizer = FakeRecognizer(SamplePage),
) {
    val pageStore = RecognizedPageStore()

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

    val captureViewModel by lazy {
        CaptureViewModel(SavedStateHandle(), recognizer, pageStore, books, settings)
    }
    val underlineViewModel by lazy {
        pageStore.put(SamplePage)
        UnderlineViewModel(SavedStateHandle(), pageStore, books, settings)
    }

    /** 앱이 꺼졌다 켜져 읽은 글이 남지 않은 상태. */
    fun underlineViewModelWithoutPage() =
        UnderlineViewModel(SavedStateHandle(), RecognizedPageStore(), books, settings)
}

internal class FakeRecognizer(private val page: BookPage?) : PageRecognizer {
    override suspend fun recognize(image: PageImage): BookPage? = page
}

private object FakeImage : PageImage {
    override fun release() = Unit
}

/** 권한 창, 사진 선택기, 카메라 없이 화면을 띄운다. 뷰파인더에는 견본 페이지를 그린다. */
internal class FakeCapturePlatform(
    var permission: CameraPermission = CameraPermission.GRANTED,
    private val cameraStatus: CameraStatus = CameraStatus.READY,
) : CapturePlatform {
    var settingsCount = 0
        private set

    @Composable
    override fun rememberCameraAccess() = CameraAccess(permission) { settingsCount++ }

    @Composable
    override fun rememberPhotoPicker(onResult: (PhotoLoader?) -> Unit): () -> Unit =
        { onResult(PhotoLoader { FakeImage }) }

    @Composable
    override fun rememberCamera(): PageCamera = object : PageCamera {
        override val status = cameraStatus
        override val hasFlash = true

        @Composable
        override fun Preview(modifier: Modifier) = SampleViewfinderPage(modifier)

        override suspend fun takePhoto(isFlashOn: Boolean): PageImage = FakeImage
    }
}

/** MainActivity와 같은 시스템 바 설정으로 시작한다. */
internal fun ComponentActivity.enableAppEdgeToEdge() {
    val style = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
}
