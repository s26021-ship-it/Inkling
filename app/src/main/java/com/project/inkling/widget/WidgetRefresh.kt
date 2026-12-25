package com.project.inkling.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.project.inkling.data.repository.BookRepository
import com.project.inkling.data.repository.QuoteRepository
import com.project.inkling.ui.share.AndroidShareImageExporter
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * 문장이나 책이 바뀌면 위젯을 바로 고친다. 사라진 문장이 있으면 공유하려고 만든 그림도 지운다.
 * 그림 파일 이름에는 문장 id가 없어 폴더를 비운다.
 */
internal fun observeRecordsForWidgets(
    context: Context,
    quoteRepository: QuoteRepository,
    bookRepository: BookRepository,
    applicationScope: CoroutineScope,
) {
    applicationScope.launch {
        // null은 앱을 막 켠 때다. 지난 실행에서 만든 그림이 남아 있을 수 있다.
        var knownQuoteIds: Set<String>? = null
        combine(quoteRepository.observeQuotes(), bookRepository.observeBooks(), ::Pair)
            .distinctUntilChanged()
            .collect { (quotes, _) ->
                val quoteIds = quotes.mapTo(mutableSetOf()) { it.quote.id }
                val known = knownQuoteIds
                launch(Dispatchers.IO) {
                    clearShareCards(
                        directory = File(
                            context.cacheDir,
                            AndroidShareImageExporter.SHARE_DIRECTORY,
                        ),
                        knownQuoteIds = known,
                        quoteIds = quoteIds,
                        nowMillis = System.currentTimeMillis(),
                    )
                }
                knownQuoteIds = quoteIds
                DailyQuoteWidget().updateAll(context)
                SmallQuoteWidget().updateAll(context)
                QuoteCountWidget().updateAll(context)
            }
    }
}

// 앱을 막 켠 때는 받는 앱이 아직 읽고 있을 수 있어 최근에 만든 그림은 남긴다.
internal fun clearShareCards(
    directory: File,
    knownQuoteIds: Set<String>?,
    quoteIds: Set<String>,
    nowMillis: Long,
) {
    val isAppStart = knownQuoteIds == null
    val isRecordRemoved = !isAppStart &&
        (quoteIds.isEmpty() || !quoteIds.containsAll(knownQuoteIds.orEmpty()))
    if (!isAppStart && !isRecordRemoved) return
    directory.listFiles()
        ?.filter { isRecordRemoved || nowMillis - it.lastModified() > RECENT_SHARE_CARD_MILLIS }
        ?.forEach { it.delete() }
}

private const val RECENT_SHARE_CARD_MILLIS = 60 * 60 * 1000L
