package com.project.inkling.di

import android.app.Application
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
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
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
    single<LibrarySource> {
        LibraryApi(
            certKey = BuildConfig.NL_API_KEY,
            callFactory = Call.Factory { request -> libraryHttpClient.newCall(request) },
            logProblem = { problem -> if (BuildConfig.DEBUG) Log.w("BookSearch", problem) },
        )
    }
    single<CoverProxy> {
        CoverProxyApi(
            endpoint = BuildConfig.COVER_PROXY_URL.toHttpUrlOrNull(),
            callFactory = Call.Factory { request -> coverProxyHttpClient.newCall(request) },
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
        if (BuildConfig.NL_API_KEY.isEmpty()) {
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
