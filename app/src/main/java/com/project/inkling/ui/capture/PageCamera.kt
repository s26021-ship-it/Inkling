package com.project.inkling.ui.capture

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

enum class CameraStatus { STARTING, READY, FAILED }

/** 찍는 중에 화면이 다시 만들어지거나 뒤로 가 카메라가 닫혔다. 사용자에게 알리지 않는다. */
class CameraClosedException(cause: Throwable? = null) : Exception(cause)

/** 화면에 있는 동안의 카메라. */
interface PageCamera {
    val status: CameraStatus
    val hasFlash: Boolean

    /** 미리보기를 그린다. 그리는 동안에만 카메라를 켠다. */
    @Composable
    fun Preview(modifier: Modifier)

    /** 뷰파인더에 보이는 영역을 메모리로 찍는다. */
    suspend fun takePhoto(isFlashOn: Boolean): PageImage
}
