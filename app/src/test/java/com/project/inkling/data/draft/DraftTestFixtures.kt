package com.project.inkling.data.draft

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import com.project.inkling.data.repository.FakeCurrentTime
import com.project.inkling.domain.CurrentTime
import com.project.inkling.domain.ReadingStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.koin.dsl.module

/** 메모리에만 두는 DAO. [isFailing]이면 DB가 고장 난 것처럼 모든 작업이 실패한다. */
class FakeDraftDao : DraftDao {
    val rows = linkedMapOf<String, DraftEntity>()
    var isFailing = false
    var writeCount = 0

    override suspend fun find(key: String): DraftEntity? = access { rows[key] }

    override suspend fun findBookIds(): List<String> = access {
        rows.values.mapNotNull(DraftEntity::bookId).distinct()
    }

    override suspend fun upsert(draft: DraftEntity) = access {
        writeCount++
        rows[draft.key] = draft
    }

    override suspend fun delete(key: String) = access { rows.remove(key).let {} }

    override suspend fun deleteOlderThan(cutoff: Long, excludedKeys: List<String>) = access {
        rows.values.removeIf { it.updatedAt < cutoff && it.key !in excludedKeys }.let {}
    }

    override suspend fun deleteByBook(bookId: String, excludedKeys: List<String>) = access {
        rows.values.removeIf { it.bookId == bookId && it.key !in excludedKeys }.let {}
    }

    override suspend fun deleteAll() = access { rows.clear() }

    private fun <T> access(operation: () -> T): T {
        check(!isFailing) { "DB 오류" }
        return operation()
    }
}

/** 실제 저장 규칙을 메모리 DAO 위에서 쓴다. 같은 [dao]로 다시 만들면 앱을 다시 켠 것과 같다. */
@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.memoryDraftStore(
    time: CurrentTime = FakeCurrentTime(),
    dao: DraftDao = FakeDraftDao(),
): DraftStore = RoomDraftStore(
    draftDao = dao,
    currentTime = time,
    coroutineScope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler)),
)

/** 화면 모듈을 앱의 Room 없이 확인할 때 넣는다. */
val memoryDraftModule = module {
    single<DraftStore> { RoomDraftStore(FakeDraftDao(), get(), get()) }
}

/** 화면이 사라질 때처럼 ViewModel을 정리한다. */
fun ViewModel.clear() {
    ViewModelStore().also { store -> store.put("cleared", this) }.clear()
}

fun quoteSaveDraft(text: String, id: String = "quote", bookId: String? = null) = QuoteSaveDraft(
    source = QuoteSaveSource(listOf("인식한 문장"), bookId = null, page = null),
    quotes = listOf(QuoteEntryDraft(id, text, thought = "")),
    page = "",
    bookId = bookId,
)

fun reviewDraft(bookId: String, review: String): ReviewDraft {
    val original = ReviewValues(ReadingStatus.WANT, null, null, null, null)
    return ReviewDraft(bookId, original, original.copy(review = review), false)
}
