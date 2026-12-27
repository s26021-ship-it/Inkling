package com.project.inkling.data.repository

import android.util.Log

// 예외 글에 기록이 섞일 수 있어 종류만 남긴다. 출시 빌드의 같은 함수는 아무것도 남기지 않는다.
internal fun logDeletionProblem(problemKind: String) {
    Log.w("QuoteDeletions", problemKind)
}
