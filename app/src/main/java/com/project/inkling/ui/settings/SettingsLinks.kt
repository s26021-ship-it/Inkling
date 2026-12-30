package com.project.inkling.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/** 약관이나 처리방침을 브라우저로 연다. 열 앱이 없으면 false다. */
internal fun Context.openDocument(url: String): Boolean = try {
    startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    true
} catch (_: ActivityNotFoundException) {
    false
}
