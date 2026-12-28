package com.project.inkling.data.backup

import android.util.Log

// 예외 글에 기록이나 파일 주소가 섞일 수 있어 종류만 남긴다. 출시 빌드의 같은 함수는 아무것도 남기지 않는다.
internal fun logBackupProblem(step: String, exception: Exception) {
    Log.w("Backup", "$step failed: ${exception.javaClass.simpleName}")
}
