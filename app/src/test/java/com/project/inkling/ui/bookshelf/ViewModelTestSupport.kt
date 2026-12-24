package com.project.inkling.ui.bookshelf

import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

/** viewModelScope가 테스트 스케줄러를 쓰게 한다. */
@OptIn(ExperimentalCoroutinesApi::class)
fun viewModelTest(body: suspend TestScope.() -> Unit) {
    val dispatcher = UnconfinedTestDispatcher()
    Dispatchers.setMain(dispatcher)
    try {
        runTest(dispatcher) { body() }
    } finally {
        Dispatchers.resetMain()
    }
}

/** WhileSubscribed 상태를 구독해 값이 흐르게 한다. */
fun TestScope.collect(state: StateFlow<*>) {
    backgroundScope.launch { state.collect {} }
}

/** 화면 없이 바꾼 입력을 snapshotFlow에 알린다. */
fun applySnapshots() = Snapshot.sendApplyNotifications()
