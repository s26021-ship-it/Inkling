package com.project.inkling.ui.capture

import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** [id]는 같은 쪽인지 알아보는 값이다. */
data class RecognizedPage(val id: String, val page: BookPage)

/** 촬영 화면이 읽은 쪽을 밑줄 긋기 화면에 넘긴다. 앱이 꺼지면 사라진다. */
class RecognizedPageStore {
    private val mutableLatest = MutableStateFlow<RecognizedPage?>(null)
    val latest: StateFlow<RecognizedPage?> = mutableLatest.asStateFlow()

    fun put(page: BookPage) {
        mutableLatest.value = RecognizedPage(UUID.randomUUID().toString(), page)
    }

    /** 촬영 흐름이 끝나면 읽은 글을 메모리에 남기지 않는다. */
    fun clear() {
        mutableLatest.value = null
    }
}
