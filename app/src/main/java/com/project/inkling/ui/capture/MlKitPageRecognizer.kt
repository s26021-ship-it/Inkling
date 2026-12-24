package com.project.inkling.ui.capture

import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** 앱에 든 한국어 모델로 기기 안에서 읽는다. */
class MlKitPageRecognizer : PageRecognizer {
    private val client by lazy {
        TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
    }

    override suspend fun recognize(image: PageImage): BookPage? {
        val bitmap = (image as BitmapPageImage).bitmap ?: return null
        val recognized = client.process(InputImage.fromBitmap(bitmap, 0)).await()
        return withContext(Dispatchers.Default) { arrangePage(straightened(recognized.quads())) }
    }

    private fun Text.quads(): List<OcrQuad> = textBlocks
        .flatMap { block -> block.lines }
        .mapNotNull { line ->
            val corners = line.cornerPoints ?: return@mapNotNull null
            OcrQuad(
                text = line.text,
                corners = corners.map { OcrPoint(it.x.toFloat(), it.y.toFloat()) },
                angleDegrees = line.angle,
            )
        }

    // Task는 취소할 수 없다. 코루틴이 취소되면 늦게 온 결과를 버린다.
    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
        addOnCompleteListener { task ->
            val failure = task.exception
            when {
                task.isCanceled -> continuation.cancel()
                failure != null -> continuation.resumeWithException(failure)
                else -> continuation.resume(task.result)
            }
        }
    }
}
