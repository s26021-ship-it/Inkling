package com.project.inkling.di

import android.app.Application
import android.content.Context
import android.util.Log
import com.project.inkling.BuildConfig
import com.project.inkling.data.cover.CoverFiles
import com.project.inkling.data.cover.CoverImageLoader
import com.project.inkling.data.cover.CoverKeeper
import com.project.inkling.data.cover.CoverProxy
import com.project.inkling.data.cover.CoverProxyApi
import com.project.inkling.data.cover.CoverRecords
import com.project.inkling.data.cover.CoverShrinker
import com.project.inkling.data.cover.CoverSource
import com.project.inkling.data.cover.CoverSupplements
import com.project.inkling.data.cover.DirectoryCoverFiles
import com.project.inkling.data.cover.FirstScreen
import com.project.inkling.data.cover.JpegCoverShrinker
import com.project.inkling.data.cover.LibraryCoverCheck
import com.project.inkling.data.cover.LibraryCoverSource
import com.project.inkling.data.cover.RoomCoverRecords
import com.project.inkling.data.cover.coverDirectory
import com.project.inkling.data.cover.coverHttpClient
import com.project.inkling.data.cover.coverProxyHttpClient
import com.project.inkling.data.proxy.PlayIntegrityProof
import com.project.inkling.data.proxy.Proof
import com.project.inkling.data.proxy.ProxySession
import com.project.inkling.data.proxy.SessionProof
import com.project.inkling.data.proxy.SessionTokens
import com.project.inkling.data.proxy.proxyEndpoints
import com.project.inkling.data.proxy.sessionHttpClient
import com.project.inkling.data.repository.BookSearchRepository
import com.project.inkling.data.repository.CacheClearingRecordsRepository
import com.project.inkling.data.repository.RecordsRepository
import com.project.inkling.data.repository.RoomRecordsRepository
import com.project.inkling.data.repository.UnavailableBookSearchRepository
import com.project.inkling.data.search.LibraryApi
import com.project.inkling.data.search.LibraryBookSearchRepository
import com.project.inkling.data.search.LibrarySource
import com.project.inkling.data.search.SearchCache
import com.project.inkling.data.search.SearchCacheDatabase
import com.project.inkling.data.search.libraryHttpClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Call
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module
import org.koin.dsl.onClose

/** 도서관 검색과 표지. [dataModule]의 검색과 [databaseModule]의 기록 지우기를 덮으므로 뒤에 둔다. */
val searchModule = module {
    single { SearchCacheDatabase.create(androidContext(), get()) } onClose { it?.close() }
    single {
        val database = get<SearchCacheDatabase>()
        val context = androidContext()
        SearchCache(
            searchPageDao = database.searchPageDao(),
            currentTime = get(),
            eraseFromWal = database::eraseFromWal,
            deleteDatabase = { database.closeAndDelete(context) },
        )
    }
    single<SessionTokens> {
        val context = androidContext()
        val logProblem = { problem: String ->
            if (BuildConfig.DEBUG) Log.w("ProxySession", problem)
            Unit
        }
        ProxySession(
            endpoint = proxyEndpoints?.session,
            callFactory = Call.Factory { request -> sessionHttpClient.newCall(request) },
            proof = sessionProof(context, logProblem),
            applicationScope = get(),
            currentTime = get(),
            logProblem = logProblem,
        )
    }
    single<LibrarySource> {
        LibraryApi(
            endpoint = proxyEndpoints?.library,
            callFactory = Call.Factory { request -> libraryHttpClient.newCall(request) },
            sessions = get(),
            logProblem = { problem -> if (BuildConfig.DEBUG) Log.w("BookSearch", problem) },
        )
    }
    single<CoverProxy> {
        CoverProxyApi(
            endpoint = proxyEndpoints?.cover,
            callFactory = Call.Factory { request -> coverProxyHttpClient.newCall(request) },
            sessions = get(),
        )
    }
    single { CoverSupplements(coverProxy = get(), applicationScope = get(), currentTime = get()) }
    single {
        LibraryCoverCheck(
            callFactory = Call.Factory { request -> coverHttpClient.newCall(request) },
            applicationScope = get(),
        )
    }
    single<BookSearchRepository> {
        if (proxyEndpoints == null) {
            UnavailableBookSearchRepository()
        } else {
            LibraryBookSearchRepository(get(), get(), get(), get(), get())
        }
    }
    single<RecordsRepository> {
        val searchCache = get<SearchCache>()
        val coverSupplements = get<CoverSupplements>()
        val coverCheck = get<LibraryCoverCheck>()
        val context = androidContext()
        CacheClearingRecordsRepository(
            records = get<RoomRecordsRepository>(),
            applicationScope = get(),
            clearCaches = {
                coverSupplements.clear()
                coverCheck.clear()
                searchCache.clear()
                withContext(Dispatchers.IO) {
                    try {
                        CoverImageLoader.clearCaches(context)
                    } catch (exception: CancellationException) {
                        throw exception
                    } catch (_: Exception) {
                        // 캐시를 못 비워도 기록은 지운다.
                    }
                }
            },
        )
    }

    single<CoverSource> {
        LibraryCoverSource(Call.Factory { request -> coverHttpClient.newCall(request) })
    }
    single<CoverShrinker> { JpegCoverShrinker() }
    single<CoverFiles> { DirectoryCoverFiles(coverDirectory(androidContext())) }
    single<CoverRecords> { RoomCoverRecords(get()) }
    single(createdAtStart = true) {
        val firstScreen = FirstScreen(androidContext().applicationContext as Application)
        CoverKeeper(
            coverRecords = get(),
            coverSource = get(),
            coverShrinker = get(),
            coverFiles = get(),
            applicationScope = get(),
            awaitFirstScreen = firstScreen::await,
        ).apply { start() }
    } onClose { keeper -> keeper?.stop() }
}

// debug 빌드는 Play에서 설치한 앱이 아니라 정해 둔 값으로 통과한다. 둘 다 없으면 인증을 건너뛴다.
private fun sessionProof(context: Context, logProblem: (String) -> Unit): SessionProof = when {
    proxyDebugToken.isNotEmpty() -> SessionProof { Proof.Debug(proxyDebugToken) }
    BuildConfig.PLAY_CLOUD_PROJECT_NUMBER > 0L -> PlayIntegrityProof(
        context = context,
        cloudProjectNumber = BuildConfig.PLAY_CLOUD_PROJECT_NUMBER,
        logProblem = logProblem,
    )

    else -> SessionProof { null }
}
