package com.project.inkling.data.repository

import com.project.inkling.domain.AppSettings
import com.project.inkling.domain.QuoteFont
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    // 앱 설정을 관찰한다.
    fun observeSettings(): Flow<AppSettings>

    // 시작 화면을 다시 보여 주지 않도록 기록한다.
    suspend fun markStartScreenSeen()

    // 알림 안내를 다시 보여 주지 않도록 기록한다.
    suspend fun markNotificationGuideSeen()

    // 알림 권한이 필요한 이유를 설명할 수 있었던 적이 있음을 남긴다. 요청 창이 막힌 것을 가릴 때 쓴다.
    suspend fun markNotificationRationaleSeen()

    // 알림을 켰는지만 저장한다. 권한 요청과 알림 예약은 하지 않는다.
    suspend fun setNotificationEnabled(isEnabled: Boolean)

    // 알림 시간만 저장한다. 알림 예약은 하지 않는다.
    suspend fun setNotificationTime(time: LocalTime)

    // 문장을 저장할 때 미리 골라 둘 책을 기억한다. 책이 없으면 바꾸지 않는다.
    suspend fun setLastSelectedBook(bookId: String): UpdateResult

    // 앱 전체의 책 문장에 쓸 글꼴을 저장한다.
    suspend fun setQuoteFont(quoteFont: QuoteFont)
}
