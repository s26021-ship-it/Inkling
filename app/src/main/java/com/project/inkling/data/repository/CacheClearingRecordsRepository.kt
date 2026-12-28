package com.project.inkling.data.repository

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async

/**
 * 기록을 지울 때 검색 캐시도 비운다. 책이 한 권도 없으면 DB 관찰로는 지운 것을 알 수 없어 여기서 함께 한다.
 *
 * @param applicationScope 부른 화면이 사라져도 기록 삭제까지 이어 가도록 앱과 수명이 같아야 한다.
 * @param clearCaches 비우지 못해도 예외를 던지지 않는다.
 */
internal class CacheClearingRecordsRepository(
    private val records: RecordsRepository,
    private val applicationScope: CoroutineScope,
    private val clearCaches: suspend () -> Unit,
) : RecordsRepository {
    override suspend fun clearAllRecords() {
        applicationScope.async {
            clearCaches()
            records.clearAllRecords()
        }.await()
    }
}
