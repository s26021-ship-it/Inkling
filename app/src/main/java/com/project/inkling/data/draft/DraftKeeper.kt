package com.project.inkling.data.draft

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.onEach

/**
 * 화면 하나의 작성 중인 내용을 저장한다. ViewModel마다 하나씩 만든다.
 *
 * [start] 전에는 이어서 쓸지 정하지 않았거나 불러오는 중이라 아무것도 쓰거나 지우지 않는다.
 *
 * @param currentDraft 지금 화면의 내용. 잃을 내용이 없으면 null이다.
 */
class DraftKeeper<T : Draft>(
    draftStore: DraftStore,
    key: DraftKey<T>,
    private val savedStateHandle: SavedStateHandle,
    private val currentDraft: () -> T?,
) {
    private val session = draftStore.open(key)

    /** 이어서 쓸지 이미 정한 화면이 다시 만들어졌다. */
    val wasDecided: Boolean = savedStateHandle.get<Boolean>(KEY_DECIDED) == true

    var isStarted = false
        private set

    // 이 화면을 열기 전에 남은 내용을 읽는다.
    suspend fun read(): T? = session.read()

    // 다시 만들어진 화면이 전에 쓴 내용을 읽는다. 같은 종류의 아래 화면이 쓴 내용이면 null이다.
    suspend fun readOwn(isOwn: (T) -> Boolean): T? = session.read(isOwn)

    // 이어서 쓸지 정했다. 남아 있던 내용을 지금 내용으로 바꾼다.
    fun start() {
        savedStateHandle[KEY_DECIDED] = true
        isStarted = true
        session.save(currentDraft())
    }

    // 계속 입력하는 동안에도 0.5초마다 저장한다. 내용을 모두 비우면 바로 지운다.
    suspend fun keepSaving(changes: Flow<T?>) {
        changes
            .onEach { draft -> if (draft == null) session.save(null) }
            .conflate()
            .collect { draft ->
                session.save(draft)
                delay(SAVE_INTERVAL_MILLIS)
            }
    }

    // 다음 저장 때를 기다리지 않고 지금 내용을 저장한다.
    fun saveNow() {
        if (isStarted) currentDraft()?.let(session::save)
    }

    // 사용자가 화면을 닫는다. 불러오는 중이거나 읽지 못했으면 남아 있던 내용을 지우지 않는다.
    fun leave() {
        if (isStarted) session.save(null)
        session.release()
    }

    // 저장했거나 책이 없어 더 필요 없는 내용을 지운다.
    fun discard() = session.discard()

    // 화면이 사라졌다. 마지막 내용을 남긴다.
    fun release() {
        saveNow()
        session.release()
    }

    private companion object {
        const val KEY_DECIDED = "draftDecided"
        const val SAVE_INTERVAL_MILLIS = 500L
    }
}
