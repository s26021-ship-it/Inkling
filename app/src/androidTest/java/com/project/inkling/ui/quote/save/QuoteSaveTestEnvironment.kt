package com.project.inkling.ui.quote.save

import android.graphics.Color
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import com.project.inkling.data.draft.inMemoryDraftModule
import com.project.inkling.data.repository.InitialRecords
import com.project.inkling.data.repository.InitialRecordsProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.project.inkling.di.appModules
import com.project.inkling.di.startInklingKoin
import com.project.inkling.domain.Book
import com.project.inkling.domain.BookSource
import com.project.inkling.domain.ReadingStatus
import java.time.Instant
import org.junit.rules.ExternalResource
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module

internal const val PRINCE_ID = "prince"

/** Figma의 책 선택 시트에 나오는 순서의 견본 책. */
internal val SampleBooks = listOf(
    testBook(PRINCE_ID, "어린 왕자", "앙투안 드 생텍쥐페리", order = 4),
    testBook("demian", "데미안", "헤르만 헤세", order = 3),
    testBook("1984", "1984", "조지 오웰", order = 2),
    testBook("metamorphosis", "변신", "프란츠 카프카", order = 1),
)

internal fun testBook(id: String, title: String, author: String, order: Long): Book {
    val addedAt = Instant.ofEpochSecond(order)
    return Book(
        id = id,
        title = title,
        author = author,
        source = BookSource.LIBRARY,
        status = ReadingStatus.WANT,
        createdAt = addedAt,
        updatedAt = addedAt,
    )
}

/** 앱이 띄운 Koin을 시험용 기록으로 바꾸고, 끝나면 되돌린다. */
internal class KoinRecordsRule(private val books: () -> List<Book>) : ExternalResource() {
    override fun before() {
        stopKoin()
        val records = module {
            single<InitialRecordsProvider> {
                object : InitialRecordsProvider {
                    override fun createInitialRecords() = InitialRecords(books = books())
                }
            }
        }
        startKoin {
            androidContext(targetContext())
            modules(appModules + records + inMemoryDraftModule)
        }
    }

    override fun after() {
        stopKoin()
        // 뒤의 테스트가 앱과 같은 구성을 쓰도록 되돌린다.
        startInklingKoin(targetContext())
    }

    private fun targetContext() = InstrumentationRegistry.getInstrumentation().targetContext
}

/** MainActivity와 같은 시스템 바와 키보드 설정 */
internal fun ComponentActivity.applyAppWindowSettings() {
    val style = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
}
