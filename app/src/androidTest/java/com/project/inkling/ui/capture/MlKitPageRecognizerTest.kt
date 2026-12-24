package com.project.inkling.ui.capture

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** 그려 만든 한글 페이지를 앱에 든 실제 모델로 읽는다. */
class MlKitPageRecognizerTest {
    private val recognizer = MlKitPageRecognizer()

    private fun pageImage(vararg lines: String, footer: String? = null): BitmapPageImage {
        val bitmap = Bitmap.createBitmap(1200, 1600, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 56f
        }
        lines.forEachIndexed { index, line ->
            canvas.drawText(line, 100f, 200f + index * 96f, paint)
        }
        footer?.let { canvas.drawText(it, 570f, 1500f, paint) }
        return BitmapPageImage(bitmap)
    }

    @Test
    fun koreanPage_isReadAndRejoined() = runBlocking {
        val image = pageImage(
            "오래 돌보고 싶다고 생각했다. 그것이 무엇",
            "인지는 아직 알 수 없었지만, 분명 오래전",
            "부터 그를 감싸고 있던 것이었다.",
            footer = "92",
        )

        val page = recognizer.recognize(image)

        assertEquals(92, page?.pageNumber)
        assertEquals(
            "오래 돌보고 싶다고 생각했다. 그것이 무엇인지는 아직 알 수 없었지만, " +
                "분명 오래전부터 그를 감싸고 있던 것이었다.",
            page?.text,
        )
    }

    @Test
    fun tiltedClockwise_keepsLineOrder() = assertTiltedOrder(8f)

    @Test
    fun tiltedCounterclockwise_keepsLineOrder() = assertTiltedOrder(-8f)

    // 긴 줄과 짧은 줄을 섞어, 기울기를 거꾸로 펴면 짧은 줄의 가운데가 줄 간격보다 크게 어긋나게 한다.
    private fun assertTiltedOrder(degrees: Float) = runBlocking {
        val lines = listOf(
            "첫째 줄은 아주 길게 이어지는 문장입니다",
            "둘째 줄",
            "셋째 줄도 아주 길게 이어지는 문장입니다",
            "넷째 줄",
            "다섯째 줄 역시 길게 이어지는 문장입니다",
        )
        val bitmap = Bitmap.createBitmap(1600, 1600, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        canvas.rotate(degrees, 800f, 800f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 52f
        }
        lines.forEachIndexed { index, line ->
            canvas.drawText(line, 250f, 600f + index * 96f, paint)
        }

        val page = recognizer.recognize(BitmapPageImage(bitmap))

        assertEquals(
            listOf("첫", "둘", "셋", "넷", "다"),
            page?.lines?.map { it.text.take(1) },
        )
    }

    @Test
    fun blankPage_hasNoText() = runBlocking {
        assertNull(recognizer.recognize(pageImage()))
    }

    @Test
    fun nonContentUri_isNotRead() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val loader = photoLoader(context, Uri.parse("${ContentResolver.SCHEME_FILE}:///x.png"))

        assertThrows(IOException::class.java) { runBlocking { loader.load() } }
    }
}
