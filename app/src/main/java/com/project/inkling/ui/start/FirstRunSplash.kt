package com.project.inkling.ui.start

import android.app.Activity
import androidx.datastore.preferences.preferencesDataStoreFile
import com.project.inkling.data.settings.SETTINGS_STORE_NAME

/**
 * 첫 실행에서만 스플래시를 앱 창이 넘겨받아 지운다. `onCreate`에서 부른다.
 *
 * 시스템이 지우면 그동안 시스템 바 아이콘이 테마 값대로 어두워져 남색 시작 화면에서 보이지 않는다.
 * 설정을 기다리지 않도록 내용은 읽지 않고 파일이 있는지만 본다.
 */
internal fun Activity.keepLightBarsAfterFirstSplash() {
    if (preferencesDataStoreFile(SETTINGS_STORE_NAME).exists()) return
    splashScreen.setOnExitAnimationListener { splashView -> splashView.remove() }
}
