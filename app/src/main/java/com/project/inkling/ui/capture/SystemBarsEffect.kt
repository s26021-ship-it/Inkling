package com.project.inkling.ui.capture

import android.view.ViewTreeObserver
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

/** 어두운 화면에 있는 동안 시스템 바 아이콘을 밝게 하고, 나가면 되돌린다. */
@Composable
internal fun LightSystemBarIconsEffect() {
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    DisposableEffect(window, view) {
        val controller = WindowCompat.getInsetsController(window, view)
        val wasStatusBarLight = controller.isAppearanceLightStatusBars
        val wasNavigationBarLight = controller.isAppearanceLightNavigationBars
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        onDispose {
            controller.isAppearanceLightStatusBars = wasStatusBarLight
            controller.isAppearanceLightNavigationBars = wasNavigationBarLight
        }
    }
}

/**
 * 시트는 별도 창이라 상태바 아이콘이 다시 어두워진다. 시트 내용 안에서 불러 그 창의 아이콘을 밝게 한다.
 *
 * Material이 창을 만들고 갱신하면서 값을 덮어쓰므로 그리기 직전마다 맞춘다.
 * 내비게이션 바 자리는 흰 시트라 그대로 둔다.
 */
@Composable
internal fun LightStatusBarIconsInSheet() {
    val view = LocalView.current
    val window = (view.parent as? DialogWindowProvider)?.window ?: return
    DisposableEffect(window, view) {
        val controller = WindowCompat.getInsetsController(window, view)
        val listener = ViewTreeObserver.OnPreDrawListener {
            // 테마에서 온 밝은 바 설정은 읽은 값에 나타나지 않아 확인하지 않고 쓴다.
            controller.isAppearanceLightStatusBars = false
            true
        }
        view.viewTreeObserver.addOnPreDrawListener(listener)
        onDispose { view.viewTreeObserver.removeOnPreDrawListener(listener) }
    }
}
