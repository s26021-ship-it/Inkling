package com.project.inkling.ui.capture

import android.graphics.Bitmap

/** 이미 똑바로 돌려놓은 사진. */
class BitmapPageImage(bitmap: Bitmap) : PageImage {
    var bitmap: Bitmap? = bitmap
        private set

    override fun release() {
        bitmap = null
    }
}
