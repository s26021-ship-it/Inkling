package com.project.inkling.data.backup

enum class BackupCreateResult { CREATED, NO_RECORDS, TOO_LARGE, FAILED }

sealed interface BackupReadResult {
    data class Ready(val file: BackupFile) : BackupReadResult

    data object Invalid : BackupReadResult

    data object NewerVersion : BackupReadResult

    data object TooLarge : BackupReadResult

    data object Failed : BackupReadResult
}

/** 문서 주소는 시스템 파일 화면이 준 content uri다. */
interface BackupRepository {
    // 셀 수 없으면 null이다.
    suspend fun countBooks(): Int?

    // 부른 화면이 사라져도 저장하거나, 못 했을 때 빈 파일을 치우는 일까지 끝낸다.
    suspend fun createBackup(documentUri: String): BackupCreateResult

    // 파일을 끝까지 읽고 검사한다. DB는 바꾸지 않는다.
    suspend fun readBackup(documentUri: String): BackupReadResult

    // 실패하면 null이고 기록은 그대로다.
    suspend fun importBackup(file: BackupFile): ImportedCounts?
}
