package com.project.inkling.data.cover

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 책장을 지켜보며 없는 표지를 받고, 어느 책에도 쓰이지 않는 파일을 지운다.
 *
 * 받기와 지우기를 한 코루틴에서 차례로 해 방금 받은 파일을 지우지 않는다.
 *
 * @param awaitFirstScreen 위젯이나 알림이 앱을 켰을 때는 받지 않도록 첫 화면이 열릴 때까지 기다린다.
 */
internal class CoverKeeper(
    private val coverRecords: CoverRecords,
    private val coverSource: CoverSource,
    private val coverShrinker: CoverShrinker,
    private val coverFiles: CoverFiles,
    private val applicationScope: CoroutineScope,
    private val fileDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val awaitFirstScreen: suspend () -> Unit,
) {
    // 받지 못한 표지는 앱을 다시 켤 때까지 다시 요청하지 않는다.
    private val failedCovers = mutableSetOf<Pair<String, String>>()
    private var job: Job? = null

    fun start() {
        job = applicationScope.launch {
            awaitFirstScreen()
            coverRecords.observeAll()
                .conflate()
                // scope에 예외 처리기가 없어 그대로 두면 앱을 켤 때마다 죽는다.
                .catch { exception -> if (exception is CancellationException) throw exception }
                .collect {
                    ignoringFailure { fetchMissingCovers() }
                    ignoringFailure { deleteUnusedFiles() }
                }
        }
    }

    // Koin을 다시 시작하면 앞의 관찰이 남지 않게 멈춘다.
    fun stop() {
        job?.cancel()
    }

    private suspend fun fetchMissingCovers() {
        // 받는 동안 책이 지워지거나 바뀔 수 있어 한 권마다 책장을 다시 읽는다.
        while (true) {
            val (bookId, coverUrl) = findMissingCover() ?: return
            var isDone = false
            try {
                isDone = fetchCover(bookId, coverUrl)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                // 한 권이 잘못돼도 나머지는 받는다.
            }
            if (!isDone) failedCovers += bookId to coverUrl
        }
    }

    private suspend fun findMissingCover(): Pair<String, String>? {
        val covers = coverRecords.readAll()
        return withContext(fileDispatcher) {
            covers.firstNotNullOfOrNull { cover ->
                val coverUrl = cover.coverUrl ?: return@firstNotNullOfOrNull null
                val target = cover.bookId to coverUrl
                // 자동 백업에서 복원하면 이름만 있고 파일은 없다.
                val hasFile = cover.coverFile?.let(coverFiles::exists) == true
                target.takeUnless { hasFile || it in failedCovers }
            }
        }
    }

    // 받는 동안 책이 바뀌어 적지 않은 것은 실패로 보지 않는다.
    private suspend fun fetchCover(bookId: String, coverUrl: String): Boolean {
        val image = coverSource.fetch(coverUrl) ?: return false
        val fileName = withContext(fileDispatcher) {
            shrinkOrNull(image)?.let(coverFiles::save)
        } ?: return false
        var isSaved = false
        try {
            isSaved = coverRecords.saveFile(bookId, coverUrl, fileName)
        } finally {
            if (!isSaved) coverFiles.delete(fileName)
        }
        return true
    }

    // 받은 이미지가 커서 메모리가 모자라면 앱이 죽는다. 그 표지만 받지 못한 것으로 둔다.
    private fun shrinkOrNull(image: ByteArray): ByteArray? =
        try {
            coverShrinker.shrink(image)
        } catch (_: OutOfMemoryError) {
            null
        }

    // 폴더를 먼저 읽고 책장을 나중에 읽는다. 책장을 읽지 못하면 예외가 나 지우지 않는다.
    private suspend fun deleteUnusedFiles() {
        val storedFiles = withContext(fileDispatcher) { coverFiles.list() }
        if (storedFiles.isEmpty()) return
        val usedFiles = coverRecords.readAll().mapNotNullTo(mutableSetOf()) { it.coverFile }
        withContext(fileDispatcher) {
            storedFiles.filterNot(usedFiles::contains).forEach(coverFiles::delete)
        }
    }

    private suspend fun ignoringFailure(action: suspend () -> Unit) {
        try {
            action()
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            // 책장이 다시 바뀌거나 앱을 다시 켤 때 이어서 한다.
        }
    }
}
