package com.project.inkling.ui.settings

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.core.app.ActivityOptionsCompat
import androidx.core.net.toUri

internal const val PICKED_DOCUMENT_URI = "content://documents/document/backup"

/** 시스템 파일 화면을 띄우지 않고 바로 [pickedUri]를 고른 것으로 한다. */
internal class FakeDocumentPicker : ActivityResultRegistryOwner {
    var pickedUri: Uri? = PICKED_DOCUMENT_URI.toUri()
    var isMissing = false
    val launchedInputs = mutableListOf<Any?>()

    override val activityResultRegistry = object : ActivityResultRegistry() {
        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?,
        ) {
            if (isMissing) throw ActivityNotFoundException()
            launchedInputs += input
            dispatchResult(requestCode, pickedUri)
        }
    }
}
