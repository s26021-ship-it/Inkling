package com.project.inkling.data.repository

interface RecordsRepository {
    // 책, 문장, 오늘의 문장 이력, 마지막에 고른 책을 모두 지운다. 나머지 설정은 남긴다.
    suspend fun clearAllRecords()
}
