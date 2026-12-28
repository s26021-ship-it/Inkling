package com.project.inkling

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.project.inkling.ui.navigation.InklingApp
import com.project.inkling.ui.start.keepLightBarsAfterFirstSplash
import com.project.inkling.ui.theme.InklingTheme
import com.project.inkling.widget.EXTRA_QUOTE_ID

class MainActivity : ComponentActivity() {
    // 위젯이나 알림에서 눌러 아직 열지 않은 문장.
    private var widgetQuoteId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 라이트 테마 고정이라 시스템이 다크 모드여도 시스템 바 아이콘은 어둡게 둔다.
        val systemBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = systemBarStyle, navigationBarStyle = systemBarStyle)
        keepLightBarsAfterFirstSplash()
        // 회전, 복원, 최근 앱에서 다시 열 때는 같은 문장으로 또 가지 않는다.
        val isFromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        val quoteId = takeWidgetQuoteId(intent)
        // 남은 extra는 모든 ViewModel의 SavedStateHandle 초기값이 된다. 다른 앱이 화면 상태를
        // 꾸며 넣지 못하게 화면을 만들기 전에 비운다.
        intent.replaceExtras(null as Bundle?)
        if (savedInstanceState == null && !isFromHistory) widgetQuoteId = quoteId
        setContent {
            InklingTheme {
                InklingApp(
                    widgetQuoteId = widgetQuoteId,
                    onWidgetQuoteHandled = { widgetQuoteId = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        takeWidgetQuoteId(intent)?.let { widgetQuoteId = it }
    }

    private fun takeWidgetQuoteId(source: Intent): String? {
        // exported라 다른 앱이 보낸 extra를 풀다가 예외가 날 수 있다.
        return runCatching {
            val quoteId = source.getStringExtra(EXTRA_QUOTE_ID)
            source.removeExtra(EXTRA_QUOTE_ID)
            quoteId
        }.getOrNull()
    }
}
