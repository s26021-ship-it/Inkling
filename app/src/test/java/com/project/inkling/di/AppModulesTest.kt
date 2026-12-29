package com.project.inkling.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.lifecycle.SavedStateHandle
import com.project.inkling.data.cover.CoverKeeper
import com.project.inkling.data.cover.LibraryCoverCheck
import com.project.inkling.data.search.SearchCache
import com.project.inkling.data.search.SearchPageDao
import com.project.inkling.ui.bookshelf.detail.SavedQuoteIds
import com.project.inkling.ui.quote.save.QuoteSaveArgs
import com.project.inkling.ui.share.ShareImageExporter
import kotlinx.coroutines.CoroutineDispatcher
import okhttp3.Call
import org.junit.Test
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.test.verify.definition
import org.koin.test.verify.injectedParameters
import org.koin.test.verify.verify

class AppModulesTest {
    @OptIn(KoinExperimentalAPI::class)
    @Test
    fun everyModuleTheAppStarts_hasEveryConstructorDependency() {
        module { includes(appModules) }.verify(
            // Context는 Application이 넣고, 나머지는 화면에서 만들 때 들어온다.
            extraTypes = listOf(
                Context::class,
                DataStore::class,
                String::class,
                Boolean::class,
                SavedStateHandle::class,
                ShareImageExporter::class,
                QuoteSaveArgs::class,
                SavedQuoteIds::class,
            ),
            // Koin에 따로 등록하지 않고 만드는 곳에서 바로 넣는 것이다.
            injections = injectedParameters(
                definition<SearchCache>(SearchPageDao::class, Function1::class),
                definition<CoverKeeper>(CoroutineDispatcher::class, Function1::class),
                definition<LibraryCoverCheck>(Call.Factory::class, Function1::class),
            ),
        )
    }
}
