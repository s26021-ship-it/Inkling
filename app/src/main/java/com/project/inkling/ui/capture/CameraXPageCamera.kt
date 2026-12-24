package com.project.inkling.ui.capture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.hardware.display.DisplayManager
import android.util.Size
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.viewfinder.core.ImplementationMode
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext

/** 뒤쪽 카메라. 사진은 파일 없이 메모리로만 받는다. */
internal class CameraXPageCamera(private val applicationContext: Context) : PageCamera {
    override var status by mutableStateOf(CameraStatus.STARTING)
        private set
    override var hasFlash by mutableStateOf(false)
        private set

    private var surfaceRequest by mutableStateOf<SurfaceRequest?>(null)
    private var viewfinderSize = IntSize.Zero

    // 미리보기와 촬영이 같은 4:3 영역을 봐야 뷰파인더에 보이는 만큼만 자를 수 있다.
    private val preview = Preview.Builder()
        .setResolutionSelector(
            ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                .build(),
        )
        .build()
    private val imageCapture = ImageCapture.Builder()
        .setResolutionSelector(
            ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                .setResolutionStrategy(
                    ResolutionStrategy(
                        CaptureSize,
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER,
                    ),
                )
                .build(),
        )
        .build()

    @Composable
    override fun Preview(modifier: Modifier) {
        val lifecycleOwner = LocalLifecycleOwner.current
        LaunchedEffect(lifecycleOwner) { bind(lifecycleOwner) }
        TargetRotationEffect()
        val sizedModifier = modifier.onSizeChanged { viewfinderSize = it }
        surfaceRequest?.let { request ->
            CameraXViewfinder(
                surfaceRequest = request,
                modifier = sizedModifier,
                // 둥근 모서리로 자르려면 화면에 함께 그려야 한다.
                implementationMode = ImplementationMode.EMBEDDED,
            )
        }
    }

    // 180도 돌리면 화면이 다시 만들어지지 않아 직접 듣는다.
    @Composable
    private fun TargetRotationEffect() {
        val view = LocalView.current
        DisposableEffect(view) {
            fun update() {
                val rotation = view.display?.rotation ?: return
                preview.targetRotation = rotation
                imageCapture.targetRotation = rotation
            }
            val displayManager = applicationContext.getSystemService(DisplayManager::class.java)
            val listener = object : DisplayManager.DisplayListener {
                override fun onDisplayAdded(displayId: Int) = Unit

                override fun onDisplayRemoved(displayId: Int) = Unit

                override fun onDisplayChanged(displayId: Int) = update()
            }
            update()
            displayManager.registerDisplayListener(listener, view.handler)
            onDispose { displayManager.unregisterDisplayListener(listener) }
        }
    }

    /** 취소될 때까지 카메라를 묶어 두고, 끝나면 자기가 묶은 것만 푼다. */
    private suspend fun bind(lifecycleOwner: LifecycleOwner) {
        var provider: ProcessCameraProvider? = null
        var camera: Camera? = null
        val stateObserver = Observer<CameraState> { state ->
            status = when {
                state.error != null -> CameraStatus.FAILED
                state.type == CameraState.Type.OPEN -> CameraStatus.READY
                else -> CameraStatus.STARTING
            }
        }
        try {
            preview.setSurfaceProvider { request -> surfaceRequest = request }
            provider = ProcessCameraProvider.awaitInstance(applicationContext)
            camera = provider.bindToLifecycle(
                lifecycleOwner,
                CameraSelector.DEFAULT_BACK_CAMERA,
                preview,
                imageCapture,
            )
            hasFlash = camera.cameraInfo.hasFlashUnit()
            camera.cameraInfo.cameraState.observe(lifecycleOwner, stateObserver)
            awaitCancellation()
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            // 뒤쪽 카메라가 없거나 열 수 없다.
            status = CameraStatus.FAILED
        } finally {
            camera?.cameraInfo?.cameraState?.removeObserver(stateObserver)
            provider?.unbind(preview, imageCapture)
            surfaceRequest = null
        }
    }

    override suspend fun takePhoto(isFlashOn: Boolean): PageImage {
        imageCapture.flashMode =
            if (isFlashOn) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
        val viewSize = viewfinderSize
        val photo = try {
            capture()
        } catch (exception: ImageCaptureException) {
            if (exception.imageCaptureError == ImageCapture.ERROR_CAMERA_CLOSED) {
                throw CameraClosedException(exception)
            }
            throw exception
        }
        try {
            return withContext(Dispatchers.Default) { BitmapPageImage(photo.visibleBitmap(viewSize)) }
        } finally {
            photo.close()
        }
    }

    // 취소한 뒤에 도착한 사진도 닫아야 다음 촬영이 막히지 않는다.
    private suspend fun capture(): ImageProxy = awaitClosingOnCancel { onSuccess, onFailure ->
        imageCapture.takePicture(
            ContextCompat.getMainExecutor(applicationContext),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) = onSuccess(image)

                override fun onError(exception: ImageCaptureException) = onFailure(exception)
            },
        )
    }

    /** 똑바로 돌리고 뷰파인더에 보이는 만큼만 남긴다. */
    private fun ImageProxy.visibleBitmap(viewSize: IntSize): Bitmap {
        val degrees = imageInfo.rotationDegrees
        val isSideways = degrees % 180 != 0
        val region = visibleRegion(
            imageWidth = cropRect.width(),
            imageHeight = cropRect.height(),
            viewWidth = if (isSideways) viewSize.height else viewSize.width,
            viewHeight = if (isSideways) viewSize.width else viewSize.height,
        )
        val scale = scaleWithin(region.width, region.height, MAX_IMAGE_PIXELS)
        val matrix = Matrix().apply {
            postScale(scale, scale)
            postRotate(degrees.toFloat())
        }
        return Bitmap.createBitmap(
            toBitmap(),
            cropRect.left + region.left,
            cropRect.top + region.top,
            region.width,
            region.height,
            matrix,
            true,
        )
    }

    private companion object {
        val CaptureSize = Size(2560, 1920)
    }
}
