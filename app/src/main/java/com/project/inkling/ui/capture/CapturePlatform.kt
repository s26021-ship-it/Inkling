package com.project.inkling.ui.capture

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect

enum class CameraPermission { UNKNOWN, GRANTED, DENIED }

data class CameraAccess(val permission: CameraPermission, val openSettings: () -> Unit)

/** 촬영 화면이 기기에서 빌려 쓰는 것. 테스트는 가짜를 넣는다. */
interface CapturePlatform {
    /** 화면에 들어오면 권한을 한 번 묻고, 돌아올 때마다 다시 확인한다. */
    @Composable
    fun rememberCameraAccess(): CameraAccess

    /** 시스템 사진 선택기를 여는 함수. 고르지 않고 닫으면 [onResult]에 null을 준다. */
    @Composable
    fun rememberPhotoPicker(onResult: (PhotoLoader?) -> Unit): () -> Unit

    @Composable
    fun rememberCamera(): PageCamera
}

object AndroidCapturePlatform : CapturePlatform {
    @Composable
    override fun rememberCameraAccess(): CameraAccess {
        val context = LocalContext.current
        var permission by rememberSaveable { mutableStateOf(CameraPermission.UNKNOWN) }
        var hasRequested by rememberSaveable { mutableStateOf(false) }
        // 권한 창이 떠 있는 동안 화면이 다시 만들어져도 거절로 보거나 다시 묻지 않는다.
        var isRequesting by rememberSaveable { mutableStateOf(false) }
        val launcher = rememberLauncherForActivityResult(RequestPermission()) { isGranted ->
            isRequesting = false
            permission = if (isGranted) CameraPermission.GRANTED else CameraPermission.DENIED
        }
        LifecycleResumeEffect(context) {
            val isGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
            when {
                isGranted -> permission = CameraPermission.GRANTED
                !hasRequested -> {
                    hasRequested = true
                    isRequesting = true
                    launcher.launch(Manifest.permission.CAMERA)
                }
                !isRequesting -> permission = CameraPermission.DENIED
            }
            onPauseOrDispose {}
        }
        return CameraAccess(
            permission = permission,
            openSettings = {
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    "package:${context.packageName}".toUri(),
                )
                try {
                    context.startActivity(intent)
                } catch (_: ActivityNotFoundException) {
                    // 앱 정보 화면이 없는 기기에서는 아무것도 하지 않는다.
                }
            },
        )
    }

    @Composable
    override fun rememberPhotoPicker(onResult: (PhotoLoader?) -> Unit): () -> Unit {
        val context = LocalContext.current.applicationContext
        val currentOnResult by rememberUpdatedState(onResult)
        val launcher = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
            currentOnResult(uri?.let { photoLoader(context, it) })
        }
        return { launcher.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }
    }

    @Composable
    override fun rememberCamera(): PageCamera {
        val context = LocalContext.current.applicationContext
        return remember(context) { CameraXPageCamera(context) }
    }
}
